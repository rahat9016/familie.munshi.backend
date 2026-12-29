package com.familiemunshi.plm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BranchBoxApiTest extends PlmApiTestBase {

    private String admin;
    private String viewer;
    private UUID branch;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM branch_boxes");
        jdbcTemplate.update("DELETE FROM styles");
        branch = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO branches (id, code, name, is_active, created_at, updated_at) "
                + "VALUES (?, ?, ?, true, now(), now())", branch, "B" + branch.toString().substring(0, 6),
                "Branch " + branch);
        admin = token(platformUser("BOX_VIEW", "BOX_CREATE", "BOX_UPDATE", "BOX_DELETE", "STYLE_VIEW",
                "STYLE_CREATE", "STYLE_UPDATE", "STYLE_DELETE"));
        viewer = token(platformUser("BOX_VIEW"));
    }

    private Map<String, Object> move(String box, int qty, String reason) {
        return Map.of("boxId", box, "articleId", "900100", "colorway", "0100", "size", "M", "qty", qty,
                "reason", reason, "reference", "ref");
    }

    @Test
    void boxesStockMovesDeliveryAndGuards() throws Exception {
        Reply created = call("POST", "/branch-boxes", admin, Map.of("branchId", branch, "code", "BX-1", "name", "Shelf"));
        assertThat(created.status()).as(created.body()).isEqualTo(201);
        String a = created.data().at("/id").asString();
        assertThat(created.data().at("/createdBy").asString()).isEqualTo("Test User");
        assertThat(call("POST", "/branch-boxes", admin, Map.of("branchId", branch, "code", "bx-1")).status()).isEqualTo(409);
        assertThat(call("POST", "/branch-boxes", viewer, Map.of("branchId", branch, "code", "X")).status()).isEqualTo(403);
        String b = call("POST", "/branch-boxes", admin, Map.of("branchId", branch, "code", "BX-2")).data().at("/id").asString();

        assertThat(call("POST", "/stock-moves", admin, move(a, 5, "PUT_IN")).data().at("/items/0/qty").asInt()).isEqualTo(5);
        call("POST", "/stock-moves", admin, move(b, 2, "PUT_IN"));
        assertThat(call("POST", "/stock-moves", admin, move(a, 9, "TAKE_OUT")).status()).isEqualTo(409);

        JsonNode stock = call("GET", "/style-stock?style=900100", admin, null).data();
        assertThat(stock.at("/bySku/900100|0100|M").asInt()).isEqualTo(7);
        assertThat(stock.at("/total").asLong()).isEqualTo(7);

        // style delete refused while pieces remain
        call("POST", "/styles", admin, Map.of("code", "900100"));
        assertThat(call("DELETE", "/styles/900100", admin, null).status()).isEqualTo(409);

        JsonNode delivered = call("POST", "/stock-moves/deliver", admin, Map.of("articleId", "900100", "colorway", "0100",
                "size", "M", "qty", 6, "reference", "ORD-1")).data();
        assertThat(delivered.at("/taken").asInt()).isEqualTo(6);
        assertThat(delivered.at("/shortQty").asInt()).isZero();
        assertThat(call("GET", "/style-stock?style=900100", admin, null).data().at("/total").asLong()).isEqualTo(1);
        JsonNode shortOne = call("POST", "/stock-moves/deliver", admin, Map.of("articleId", "900100", "colorway", "0100",
                "size", "M", "qty", 3)).data();
        assertThat(shortOne.at("/shortQty").asInt()).isEqualTo(2);

        // order delivery resolves codes through the style SKUs
        call("POST", "/stock-moves", admin, move(a, 4, "PUT_IN"));
        Reply sku = call("PUT", "/styles/900100/sections/styleSkus", admin, Map.of("version", 0, "data",
                java.util.List.of(Map.of("id", "k1", "styleSku", "900100-0100-M", "variantProduction", "VP-1",
                        "colorway", "0100", "size", "M"))));
        assertThat(sku.status()).as(sku.body()).isEqualTo(200);
        JsonNode order = call("POST", "/stock-moves/deliver-order", admin, Map.of("reference", "ORD-2", "lines",
                java.util.List.of(Map.of("code", "VP-1", "qty", 3), Map.of("code", "unknown", "qty", 1)))).data();
        assertThat(order.at("/taken").asInt()).isEqualTo(3);
        assertThat(order.at("/unmatched").asInt()).isEqualTo(1);
        call("POST", "/stock-moves", admin, move(a, 1, "TAKE_OUT"));

        JsonNode ledger = call("GET", "/branch-boxes/" + a + "/moves", viewer, null).data();
        assertThat(ledger.size()).isGreaterThanOrEqualTo(4);
        assertThat(ledger.at("/0/qty").asInt()).isEqualTo(5);
        assertThat(ledger.at("/0/by").asString()).isEqualTo("Test User");

        assertThat(call("GET", "/branch-boxes?branchId=" + branch, viewer, null).data().size()).isEqualTo(2);
        call("POST", "/stock-moves", admin, move(b, 1, "PUT_IN"));
        assertThat(call("DELETE", "/branch-boxes/" + b, admin, null).status()).isEqualTo(409);
        assertThat(call("DELETE", "/branch-boxes/" + a, admin, null).status()).isEqualTo(200);
        assertThat(call("PATCH", "/branch-boxes/" + b, admin, Map.of("name", "Back room")).data().at("/name").asString())
                .isEqualTo("Back room");
    }
}
