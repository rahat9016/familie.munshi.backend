package com.familiemunshi.plm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ReportApiTest extends PlmApiTestBase {

    private String admin;

    @BeforeEach
    void setUp() {
        // Reports count teamwear AND shop orders; other tests in the shared
        // container (ShopOrderApiTest) leave shop orders behind.
        jdbcTemplate.update("DELETE FROM shop_orders");
        jdbcTemplate.update("DELETE FROM teamwear_orders");
        jdbcTemplate.update("DELETE FROM styles");
        admin = token(platformUser("REPORT_VIEW", "STYLE_VIEW", "STYLE_CREATE", "STYLE_UPDATE"));
    }

    private Map<String, Object> order(String email, String target, int qty, double price) {
        return Map.of("targetDate", target,
                "customer", Map.of("name", "Club " + email, "email", email, "warehouseLocation", "Berlin"),
                "lines", List.of(Map.of("articleId", "930001", "colorway", "0100", "size", "M", "qty", qty,
                        "price", price, "title", "Jersey")));
    }

    @Test
    void figuresComeFromOrders() throws Exception {
        call("POST", "/styles", admin, Map.of("code", "930001"));
        String future = LocalDate.now().plusDays(30).toString();
        String past = LocalDate.now().minusDays(1).toString();
        call("POST", "/public/teamwear-orders", null, order("a@x.de", future, 10, 11.9));
        call("POST", "/public/teamwear-orders", null, order("b@x.de", past, 5, 11.9));
        String cancelled = call("POST", "/public/teamwear-orders", null, order("c@x.de", future, 1, 100)).data()
                .at("/number").asString();
        call("POST", "/public/teamwear-orders/" + cancelled + "/cancel", null, Map.of("email", "c@x.de"));

        JsonNode stats = call("GET", "/reports/dashboard/stats", admin, null).data();
        assertThat(stats.size()).isEqualTo(4);
        assertThat(stats.at("/1/key").asString()).isEqualTo("total-orders");
        assertThat(stats.at("/1/value").asString()).isEqualTo("2");
        assertThat(stats.at("/0/value").asString()).contains("178,50");
        assertThat(stats.at("/3/change").asString()).isEqualTo("1 open");

        JsonNode revenue = call("GET", "/reports/dashboard/revenue?months=3", admin, null).data();
        assertThat(revenue.at("/points").size()).isEqualTo(3);
        assertThat(revenue.at("/points/2/orders").asInt()).isEqualTo(2);

        JsonNode best = call("GET", "/reports/dashboard/best-selling", admin, null).data();
        assertThat(best.at("/0/name").asString()).isEqualTo("Jersey");
        assertThat(best.at("/0/sold").asInt()).isEqualTo(15);

        JsonNode recent = call("GET", "/reports/dashboard/recent-orders", admin, null).data();
        assertThat(recent.size()).isEqualTo(3);
        assertThat(recent.at("/0/status").asString()).isEqualTo("Cancelled");
        assertThat(recent.findValuesAsString("status")).contains("Completed", "Processing");

        JsonNode hall = call("GET", "/reports/town-hall", admin, null).data();
        assertThat(hall.at("/quarters").size()).isEqualTo(4);
        int q = (LocalDate.now().getMonthValue() - 1) / 3;
        assertThat(hall.at("/quarters/" + q + "/totalOrderNumber").asInt()).isEqualTo(2);
        assertThat(hall.at("/quarters/" + q + "/completedPayment").decimalValue()).isEqualByComparingTo("59.50");
        assertThat(hall.at("/quarters/" + q + "/taxAmount").decimalValue()).isEqualByComparingTo("28.50");
        assertThat(hall.at("/quarters/" + q + "/locationZone").asString()).isEqualTo("Berlin");
        assertThat(hall.at("/magicBoard").size()).isEqualTo(4);
        assertThat(hall.at("/noticeBoard/0/success").asInt()).isEqualTo(2);
        assertThat(hall.at("/noticeBoard/0/failure").asInt()).isEqualTo(1);

        assertThat(call("GET", "/reports/town-hall", token(platformUser("STYLE_VIEW")), null).status()).isEqualTo(403);
    }
}
