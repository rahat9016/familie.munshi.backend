package com.familiemunshi.migration;

import com.familiemunshi.service.enums.CellCommentOwnerType;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;

/**
 * Database-level integrity rules from the 2026-12-29 audit (V38-V45), checked
 * directly with SQL against PostgreSQL 16 so they hold no matter which code
 * path writes the data.
 */
@Testcontainers
class DatabaseIntegrityTest {

    private static final String FK = "23503";
    private static final String UNIQUE = "23505";
    private static final String CHECK = "23514";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    private static JdbcTemplate jdbc;
    private static TransactionTemplate tx;

    @BeforeAll
    static void migrate() {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").load().migrate();
        jdbc = new JdbcTemplate(ds);
        tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    }

    // ------------------------------------------------------------- H2 / H3

    @Test
    void branchWithBoxesCannotBeDeleted() {
        UUID branch = branch();
        box(branch, "A");

        expect(FK, () -> jdbc.update("DELETE FROM branches WHERE id = ?", branch));
        assertThat(count("SELECT count(*) FROM branch_boxes WHERE branch_id = ?", branch)).isEqualTo(1);
    }

    @Test
    void deletingEmptyBoxKeepsItsStockHistory() {
        UUID branch = branch();
        UUID box = box(branch, "BOX-7");
        UUID move = move(box, branch, "BOX-7");

        jdbc.update("DELETE FROM branch_boxes WHERE id = ?", box);

        var row = jdbc.queryForMap("SELECT box_id, box_code, branch_id FROM stock_moves WHERE id = ?", move);
        assertThat(row.get("box_id")).isNull();
        assertThat(row.get("box_code")).isEqualTo("BOX-7");
        assertThat(row.get("branch_id")).isEqualTo(branch);
    }

    @Test
    void stockMoveMustRecordItsBoxBranch() {
        UUID branchA = branch();
        UUID branchB = branch();
        UUID box = box(branchA, "A");

        expect(FK, () -> move(box, branchB, "A"));
        expect(FK, () -> move(null, UUID.randomUUID(), "gone"));
    }

    // ------------------------------------------------------------------ H4

    @Test
    void classificationCodeIsUniqueIgnoringCase() {
        String code = "PC" + suffix();
        classification(code.toUpperCase());

        expect(UNIQUE, () -> classification(code.toLowerCase()));
    }

    // ------------------------------------------------------------------ H5

    @Test
    void roleNamesAreUniquePerScopeAndBranch() {
        String name = "Role " + suffix();
        UUID branchA = branch();
        UUID branchB = branch();

        role("PLATFORM", null, name);
        expect(UNIQUE, () -> role("PLATFORM", null, name.toUpperCase()));

        role("BRANCH", branchA, name);
        role("BRANCH", branchB, name);
        expect(UNIQUE, () -> role("BRANCH", branchA, name.toLowerCase()));
    }

    @Test
    void roleScopeMustMatchBranch() {
        expect(CHECK, () -> role("BRANCH", null, "Branch without branch " + suffix()));
        expect(CHECK, () -> role("PLATFORM", branch(), "Platform with branch " + suffix()));
    }

    // ------------------------------------------------------------------ H6

    @Test
    void shopOrderMoneyAndPaymentRules() {
        order("O-" + suffix(), "100.00", "10.00", "5.00", "95.00", "COD", "EUR");
        order("O-" + suffix(), "0.00", "0.00", "0.00", "0.00", "COD", "EUR");

        expect(CHECK, () -> order("O-" + suffix(), "100.00", "10.00", "5.00", "99.00", "COD", "EUR"));
        expect(CHECK, () -> order("O-" + suffix(), "10.00", "20.00", "0.00", "0.00", "COD", "EUR"));
        expect(CHECK, () -> order("O-" + suffix(), "10.00", "0.00", "0.00", "10.00", "BITCOIN", "EUR"));
        expect(CHECK, () -> order("O-" + suffix(), "10.00", "0.00", "0.00", "10.00", "COD", "eur"));
    }

    // ------------------------------------------------------------------ M1

    @Test
    void returnedItemMustBelongToTheOrder() {
        String orderA = "O-" + suffix();
        String orderB = "O-" + suffix();
        order(orderA, "10.00", "0.00", "0.00", "10.00", "COD", "EUR");
        order(orderB, "10.00", "0.00", "0.00", "10.00", "COD", "EUR");
        UUID itemOfB = orderItem(orderB);

        expect(FK, () -> orderReturn(orderA, itemOfB));
        orderReturn(orderB, itemOfB);
    }

    // ------------------------------------------------------------------ M2

    @Test
    void branchRoleNeedsMembershipAndRoleOfSameBranch() {
        UUID branchA = branch();
        UUID branchB = branch();
        UUID user = user();
        UUID roleA = role("BRANCH", branchA, "Staff " + suffix());
        UUID roleB = role("BRANCH", branchB, "Staff " + suffix());
        UUID platform = role("PLATFORM", null, "Platform " + suffix());

        expect(FK, () -> branchRole(user, branchA, roleA));

        membership(user, branchA);
        branchRole(user, branchA, roleA);
        expect(FK, () -> branchRole(user, branchA, roleB));
        expect(FK, () -> branchRole(user, branchA, platform));

        jdbc.update("DELETE FROM user_branches WHERE user_id = ? AND branch_id = ?", user, branchA);
        assertThat(count("SELECT count(*) FROM user_branch_roles WHERE user_id = ?", user)).isZero();
    }

    // ------------------------------------------------------------------ M3

    @Test
    void teamwearTargetDateIsADateAndCustomerIsAUser() {
        assertThat(jdbc.queryForObject("""
                SELECT data_type FROM information_schema.columns
                WHERE table_name = 'teamwear_orders' AND column_name = 'target_date'
                """, String.class)).isEqualTo("date");

        UUID customer = user();
        String number = "T-" + suffix();
        jdbc.update("INSERT INTO teamwear_orders (number, customer_id, email, customer, lines, target_date) "
                + "VALUES (?, ?, 'c@example.test', '{}', '[]', DATE '2027-03-01')", number, customer);
        expect(FK, () -> jdbc.update("INSERT INTO teamwear_orders (number, customer_id, email, customer, lines) "
                + "VALUES (?, ?, 'c@example.test', '{}', '[]')", "T-" + suffix(), UUID.randomUUID()));

        jdbc.update("DELETE FROM users WHERE id = ?", customer);
        assertThat(jdbc.queryForObject("SELECT customer_id FROM teamwear_orders WHERE number = ?", UUID.class, number))
                .isNull();
    }

    // ------------------------------------------------------------------ M4

    @Test
    void ownerTypeMustBeKnown() {
        expect(CHECK, () -> jdbc.update("INSERT INTO cell_comments (id, owner_type, owner_id, row_key, column_key, html, "
                + "color, created_at, updated_at) VALUES (?, 'NOPE', ?, '', 'c', 'x', '', now(), now())",
                UUID.randomUUID(), UUID.randomUUID()));
        expect(CHECK, () -> jdbc.update("INSERT INTO attachments (id, owner_type, owner_id, file_key, file_name, "
                + "content_type, size_bytes) VALUES (?, 'NOPE', ?, 'k', 'f', 't', 1)",
                UUID.randomUUID(), UUID.randomUUID()));
    }

    /** A new CellCommentOwnerType without a migration would make every insert of that type fail. */
    @Test
    void ownerTypeChecksListEveryEnumValue() {
        for (String constraint : new String[]{"ck_cell_comments_owner_type", "ck_attachments_owner_type"}) {
            String definition = jdbc.queryForObject(
                    "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = ?", String.class, constraint);
            Arrays.stream(CellCommentOwnerType.values()).forEach(t -> {
                if (!definition.contains("'" + t.name() + "'")) {
                    fail(constraint + " does not allow " + t.name()
                            + ": add it to the CHECK in a new migration (see V43).");
                }
            });
        }
    }

    // ------------------------------------------------------------------ M5

    @Test
    void rolePermissionsHasCompositePrimaryKey() {
        assertThat(jdbc.queryForObject("""
                SELECT pg_get_constraintdef(oid) FROM pg_constraint
                WHERE conrelid = 'role_permissions'::regclass AND contype = 'p'
                """, String.class)).isEqualTo("PRIMARY KEY (role_id, permission_id)");

        UUID role = role("PLATFORM", null, "Perm " + suffix());
        UUID permission = jdbc.queryForObject("SELECT id FROM permissions LIMIT 1", UUID.class);
        jdbc.update("INSERT INTO role_permissions (role_id, permission_id) VALUES (?, ?)", role, permission);
        expect(UNIQUE, () -> jdbc.update("INSERT INTO role_permissions (role_id, permission_id) VALUES (?, ?)",
                role, permission));
    }

    // ------------------------------------------------------------------ M9

    @Test
    void supplierCurrencyIsAnIsoCode() {
        supplier("USD");
        supplier(null);
        expect(CHECK, () -> supplier("usd"));
        expect(CHECK, () -> supplier("US$"));
    }

    // ------------------------------------------------------------- L1 / L2

    @Test
    void redundantIndexesAreGoneAndForeignKeysAreIndexed() {
        assertThat(jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE indexname IN ('idx_user_email', "
                + "'idx_branch_code', 'idx_branch_name', 'idx_categories_department_id', 'idx_cell_comments_owner', "
                + "'idx_ubr_user_branch')", String.class)).isEmpty();
        assertThat(jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE indexname IN ("
                + "'idx_role_permissions_permission', 'idx_user_branch_roles_role', 'idx_chat_messages_sender', "
                + "'idx_shop_order_returns_item', 'idx_shop_orders_teamwear')", String.class)).hasSize(5);
    }

    // ------------------------------------------------------------ rollback

    @Test
    void failedStatementRollsBackTheWholeTransaction() {
        UUID branch = UUID.randomUUID();
        assertThatThrownBy(() -> tx.executeWithoutResult(s -> {
            insertBranch(branch);
            role("BRANCH", null, "Broken " + suffix());
        })).isInstanceOf(DataAccessException.class);

        assertThat(count("SELECT count(*) FROM branches WHERE id = ?", branch)).isZero();
    }

    // ------------------------------------------------------------- helpers

    private static void expect(String sqlState, Runnable statement) {
        assertThatThrownBy(statement::run)
                .isInstanceOf(DataAccessException.class)
                .satisfies(e -> assertThat(sqlState(e)).as("SQLSTATE of %s", e.getMessage()).isEqualTo(sqlState));
    }

    private static String sqlState(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SQLException s && s.getSQLState() != null) return s.getSQLState();
        }
        return null;
    }

    private static String suffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private static long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private static UUID branch() {
        UUID id = UUID.randomUUID();
        insertBranch(id);
        return id;
    }

    private static void insertBranch(UUID id) {
        String code = "B" + suffix();
        jdbc.update("INSERT INTO branches (id, code, name, is_active, created_at, updated_at) "
                + "VALUES (?, ?, ?, true, now(), now())", id, code, "Branch " + code);
    }

    private static UUID box(UUID branch, String code) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO branch_boxes (id, branch_id, code) VALUES (?, ?, ?)", id, branch, code);
        return id;
    }

    private static UUID move(UUID box, UUID branch, String boxCode) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO stock_moves (id, box_id, box_code, branch_id, style_number, colorway, size, qty, reason) "
                + "VALUES (?, ?, ?, ?, 'S1', 'C1', 'M', 1, 'PUT_IN')", id, box, boxCode, branch);
        return id;
    }

    private static void classification(String code) {
        jdbc.update("INSERT INTO product_classifications (id, code, name, level, sort_order, description, is_active, "
                        + "created_at, updated_at) VALUES (?, ?, ?, 'GROUP', ?, '', true, now(), now())",
                UUID.randomUUID(), code, "Group " + code, (int) (Math.random() * 1_000_000_000));
    }

    private static UUID role(String scope, UUID branch, String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO roles (id, name, scope, branch_id, is_active, is_system, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, true, false, now(), now())", id, name, scope, branch);
        return id;
    }

    private static UUID user() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, first_name, last_name, password, salt, is_active, created_at, "
                + "updated_at) VALUES (?, ?, 'T', 'U', 'x', 'x', true, now(), now())", id, id + "@example.test");
        return id;
    }

    private static void membership(UUID user, UUID branch) {
        jdbc.update("INSERT INTO user_branches (id, user_id, branch_id, created_at) VALUES (?, ?, ?, now())",
                UUID.randomUUID(), user, branch);
    }

    private static void branchRole(UUID user, UUID branch, UUID role) {
        jdbc.update("INSERT INTO user_branch_roles (id, user_id, branch_id, role_id, created_at) "
                + "VALUES (?, ?, ?, ?, now())", UUID.randomUUID(), user, branch, role);
    }

    private static void order(String number, String subtotal, String discount, String shipping, String total,
                              String payment, String currency) {
        jdbc.update("INSERT INTO shop_orders (number, email, phone, first_name, last_name, shipping_address, "
                        + "payment_method, currency, subtotal, discount, shipping_cost, total) VALUES "
                        + "(?, 'o@example.test', '1', 'A', 'B', '{}', ?, ?, ?::numeric, ?::numeric, ?::numeric, ?::numeric)",
                number, payment, currency, subtotal, discount, shipping, total);
    }

    private static UUID orderItem(String order) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO shop_order_items (id, order_number, style_number, slug, title, unit_price, list_price, "
                + "qty) VALUES (?, ?, 'S1', 's', 't', 10, 10, 1)", id, order);
        return id;
    }

    private static void orderReturn(String order, UUID item) {
        jdbc.update("INSERT INTO shop_order_returns (id, order_number, item_id, qty, reason) VALUES (?, ?, ?, 1, 'x')",
                UUID.randomUUID(), order, item);
    }

    private static void supplier(String currency) {
        String code = "S" + suffix();
        jdbc.update("INSERT INTO suppliers (id, code, name, currency, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, now(), now())", UUID.randomUUID(), code, "Supplier " + code, currency);
    }
}
