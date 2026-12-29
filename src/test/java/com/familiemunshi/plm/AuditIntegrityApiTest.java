package com.familiemunshi.plm;

import com.familiemunshi.jpa.daos.UserDao;
import com.familiemunshi.service.PermissionAuthorizationService;
import com.familiemunshi.service.RoleService;
import com.familiemunshi.service.UserService;
import com.familiemunshi.service.entities.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Application behaviour that changed with the 2026-12-29 database audit
 * (V38-V45): it must keep working through the real services and HTTP API.
 */
class AuditIntegrityApiTest extends PlmApiTestBase {

    @Autowired private UserService userService;
    @Autowired private RoleService roleService;
    @Autowired private PermissionAuthorizationService authorization;

    private UUID branch() {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO branches (id, code, name, is_active, created_at, updated_at) "
                + "VALUES (?, ?, ?, true, now(), now())", id, "B" + id.toString().substring(0, 6), "Branch " + id);
        return id;
    }

    /** M2: a user created with a branch role gets the membership the permission check needs. */
    @Test
    void branchUserCreatedWithRoleGetsMembershipAndBranchPermission() {
        UUID branch = branch();
        UUID role = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO roles (id, name, scope, branch_id, is_active, is_system, created_at, updated_at) "
                + "VALUES (?, ?, 'BRANCH', ?, true, false, now(), now())", role, "Staff " + role, branch);
        jdbcTemplate.update("INSERT INTO role_permissions (role_id, permission_id) "
                + "SELECT ?, id FROM permissions WHERE name = 'BRANCH_READ'", role);
        UserDao caller = platformUser("USER_CREATE", "USER_ROLE_ASSIGN");

        User created = userService.createUserWithRole(caller.getId(),
                new User(null, null, "Branch", "Staff", UUID.randomUUID() + "@example.test", null,
                        "Str0ng!Passw0rd", true, null, null),
                role, branch, null);

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM user_branches WHERE user_id = ? AND branch_id = ?",
                Integer.class, created.id(), branch)).isEqualTo(1);
        assertThatCode(() -> authorization.requireBranchPermission(created.id(), branch, "BRANCH_READ"))
                .doesNotThrowAnyException();
    }

    /** M6: permissions are LAZY now; the non-transactional read still returns them. */
    @Test
    void rolePermissionsLoadWithoutOpenSession() {
        UserDao user = platformUser("STYLE_VIEW", "STYLE_UPDATE");
        UUID role = jdbcTemplate.queryForObject("SELECT role_id FROM user_platform_roles WHERE user_id = ?",
                UUID.class, user.getId());

        assertThat(roleService.getRolePermissions(role).permissionCodes())
                .containsExactlyInAnyOrder("STYLE_VIEW", "STYLE_UPDATE");
    }

    /** H2/H3: deleting an empty box keeps its ledger, now with the box code. */
    @Test
    void deletedBoxKeepsStockHistory() throws Exception {
        String admin = token(platformUser("BOX_VIEW", "BOX_CREATE", "BOX_UPDATE", "BOX_DELETE"));
        UUID branch = branch();
        String box = call("POST", "/branch-boxes", admin, Map.of("branchId", branch, "code", "KEEP-1"))
                .data().at("/id").asString();
        call("POST", "/stock-moves", admin, move(box, 2, "PUT_IN"));
        call("POST", "/stock-moves", admin, move(box, 2, "TAKE_OUT"));

        JsonNode moves = call("GET", "/branch-boxes/" + box + "/moves", admin, null).data();
        assertThat(moves.size()).isEqualTo(2);
        assertThat(moves.at("/0/boxCode").asString()).isEqualTo("KEEP-1");

        assertThat(call("DELETE", "/branch-boxes/" + box, admin, null).status()).isEqualTo(200);
        assertThat(jdbcTemplate.queryForList("SELECT box_code FROM stock_moves WHERE box_id IS NULL AND branch_id = ?",
                String.class, branch)).containsExactly("KEEP-1", "KEEP-1");
    }

    private static Map<String, Object> move(String box, int qty, String reason) {
        return Map.of("boxId", box, "articleId", "900200", "colorway", "0100", "size", "M", "qty", qty,
                "reason", reason, "reference", "ref");
    }

    /** M3: target_date is a DATE in the database, the API keeps "yyyy-MM-dd" / "". */
    @Test
    void teamwearTargetDateKeepsApiContract() throws Exception {
        String admin = token(platformUser("STYLE_VIEW", "STYLE_CREATE", "STYLE_UPDATE"));
        call("POST", "/styles", admin, Map.of("code", "910777"));
        Map<String, Object> customer = Map.of("name", "Club", "email", "club@example.com", "contactNumber", "1");
        List<Map<String, Object>> lines = List.of(Map.of("articleId", "910777", "colorway", "0100", "size", "M",
                "qty", 1, "price", 9.5));

        Reply dated = call("POST", "/public/teamwear-orders", null,
                Map.of("targetDate", "2027-03-01", "customer", customer, "lines", lines));
        assertThat(dated.status()).as(dated.body()).isEqualTo(201);
        assertThat(dated.data().at("/targetDate").asString()).isEqualTo("2027-03-01");

        Reply none = call("POST", "/public/teamwear-orders", null, Map.of("customer", customer, "lines", lines));
        assertThat(none.status()).as(none.body()).isEqualTo(201);
        assertThat(none.data().at("/targetDate").asString()).isEmpty();

        assertThat(call("POST", "/public/teamwear-orders", null,
                Map.of("targetDate", "2027-02-30", "customer", customer, "lines", lines)).status()).isEqualTo(400);
    }

    /** M9: supplier currency is an ISO code; case is normalised, names are refused. */
    @Test
    void supplierCurrencyIsIsoCode() throws Exception {
        String admin = token(platformUser("SUPPLIER_VIEW", "SUPPLIER_CREATE", "SUPPLIER_UPDATE"));
        String id = call("POST", "/suppliers", admin, Map.of("name", "Currency " + UUID.randomUUID()))
                .data().at("/id").asString();

        Reply ok = call("PATCH", "/suppliers/" + id, admin, Map.of("currency", "usd"));
        assertThat(ok.status()).as(ok.body()).isEqualTo(200);
        assertThat(ok.data().at("/currency").asString()).isEqualTo("USD");
        assertThat(call("PATCH", "/suppliers/" + id, admin, Map.of("currency", "US Dollar")).status()).isEqualTo(400);
    }
}
