package com.familiemunshi.plm;

import com.familiemunshi.jpa.daos.UserDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/** Web-shop checkout, customer cancel/returns, admin order desk and coupons. */
class ShopOrderApiTest extends PlmApiTestBase {

    private String admin;

    @BeforeEach
    void setUp() throws Exception {
        jdbcTemplate.update("DELETE FROM shop_orders");
        jdbcTemplate.update("DELETE FROM coupons");
        jdbcTemplate.update("DELETE FROM styles");
        when(fileStorageService.getPublicUrl(anyString())).thenAnswer(i -> "https://minio.test/b/" + i.getArgument(0));
        admin = token(platformUser("STYLE_VIEW", "STYLE_CREATE", "STYLE_UPDATE", "ORDER_READ", "ORDER_UPDATE",
                "COUPON_VIEW", "COUPON_CREATE", "COUPON_UPDATE", "COUPON_DELETE"));
        call("POST", "/styles", admin, Map.of("code", "920001"));
        Reply pub = call("PUT", "/published-styles/920001", admin, Map.of("data", Map.of("slug", "classic-tee",
                "title", "Classic Tee", "price", 40, "sizes", List.of("S", "M"),
                "colors", List.of(Map.of("code", "0100", "label", "White", "discount", 25, "media", List.of("https://x.test/a.jpg")),
                        Map.of("code", "0200", "label", "Black", "discount", 0, "media", List.of())))));
        assertThat(pub.status()).as(pub.body()).isEqualTo(200);
    }

    private UserDao customer() {
        return userRepository.save(UserDao.builder().firstName("Shop").lastName("Customer")
                .email(UUID.randomUUID() + "@example.test").password("x").salt("x").build());
    }

    private Map<String, Object> order(String email, String coupon, String payment, Map<String, Object>... lines) {
        Map<String, Object> m = new HashMap<>();
        m.put("customer", Map.of("firstName", "Rina", "lastName", "Akter", "email", email, "phone", "0170000"));
        m.put("shippingAddress", Map.of("country", "Germany", "city", "Berlin", "addressLine1", "Hauptstr. 1", "zipCode", "10115"));
        m.put("paymentMethod", payment);
        m.put("items", List.of(lines));
        if (coupon != null) m.put("couponCode", coupon);
        return m;
    }

    private static Map<String, Object> line(String color, String size, int qty) {
        return Map.of("slug", "classic-tee", "color", color, "size", size, "qty", qty);
    }

    @Test
    void checkoutPricesOnServerAndAppliesCoupon() throws Exception {
        Reply c = call("POST", "/coupons", admin, Map.of("code", "save10", "discountType", "PERCENTAGE",
                "discountValue", 10, "usageLimit", 1));
        assertThat(c.status()).as(c.body()).isEqualTo(201);
        assertThat(c.data().at("/code").asString()).isEqualTo("SAVE10");
        assertThat(call("POST", "/coupons", admin, Map.of("code", "SAVE10", "discountType", "FIXED", "discountValue", 5)).status())
                .isEqualTo(409);

        Reply quote = call("POST", "/public/coupons/validate", null, Map.of("code", "save10", "subtotal", 100));
        assertThat(quote.status()).as(quote.body()).isEqualTo(200);
        assertThat(quote.data().at("/discount").decimalValue()).isEqualByComparingTo("10");

        // White is 25 % off: 2 × 30 + 1 × 40 (black) = 100, minus 10 %.
        Reply placed = call("POST", "/public/shop-orders", null,
                order("guest@example.test", "SAVE10", "COD", line("White", "M", 2), line("0200", "S", 1)));
        assertThat(placed.status()).as(placed.body()).isEqualTo(201);
        JsonNode o = placed.data();
        assertThat(o.at("/number").asString()).startsWith("FM-");
        assertThat(o.at("/subtotal").decimalValue()).isEqualByComparingTo("100");
        assertThat(o.at("/discount").decimalValue()).isEqualByComparingTo("10");
        assertThat(o.at("/total").decimalValue()).isEqualByComparingTo("90");
        assertThat(o.at("/items/0/unitPrice").decimalValue()).isEqualByComparingTo("30");
        assertThat(o.at("/items/0/image").asString()).isEqualTo("https://x.test/a.jpg");
        assertThat(o.at("/status").asString()).isEqualTo("PLACED");

        // Coupon used up, card not available, unknown size / product rejected.
        assertThat(call("POST", "/public/shop-orders", null, order("g@example.test", "SAVE10", "COD", line("White", "M", 1))).status())
                .isEqualTo(400);
        assertThat(call("POST", "/public/shop-orders", null, order("g@example.test", null, "CARD", line("White", "M", 1))).status())
                .isEqualTo(400);
        assertThat(call("POST", "/public/shop-orders", null, order("g@example.test", null, "COD", line("White", "XL", 1))).status())
                .isEqualTo(400);

        // Guest lookup needs the right e-mail; guest cancel works while PLACED.
        String n = o.at("/number").asString();
        assertThat(call("POST", "/public/shop-orders/lookup", null, Map.of("number", n, "email", "other@example.test")).status())
                .isEqualTo(404);
        assertThat(call("POST", "/public/shop-orders/lookup", null, Map.of("number", n, "email", "GUEST@example.test")).status())
                .isEqualTo(200);
        Reply cancelled = call("POST", "/public/shop-orders/" + n + "/cancel", null, Map.of("email", "guest@example.test"));
        assertThat(cancelled.data().at("/status").asString()).isEqualTo("CANCELLED");
        assertThat(call("POST", "/public/shop-orders/" + n + "/cancel", null, Map.of("email", "guest@example.test")).status())
                .isEqualTo(400);
    }

    @Test
    void customerOrdersFlowThroughDeskAndReturns() throws Exception {
        UserDao me = customer();
        String token = token(me);
        String other = token(customer());
        Reply placed = call("POST", "/public/shop-orders", token, order(me.getEmail(), null, "COD", line("Black", "M", 3)));
        String n = placed.data().at("/number").asString();

        assertThat(call("GET", "/shop-orders/mine", token, null).data().size()).isEqualTo(1);
        assertThat(call("GET", "/shop-orders/mine/" + n, other, null).status()).isEqualTo(404);
        assertThat(call("GET", "/shop-orders", token, null).status()).isEqualTo(403);

        // Desk: list + search, forward-only status, payment.
        Reply list = call("GET", "/shop-orders?search=" + n, admin, null);
        assertThat(list.status()).as(list.body()).isEqualTo(200);
        assertThat(list.data().size()).isEqualTo(1);
        assertThat(call("PATCH", "/shop-orders/" + n + "/status", admin, Map.of("status", "SHIPPED", "trackingNumber", "DHL-1")).status())
                .isEqualTo(200);
        assertThat(call("POST", "/shop-orders/mine/" + n + "/cancel", token, Map.of()).status()).isEqualTo(400);
        assertThat(call("PATCH", "/shop-orders/" + n + "/status", admin, Map.of("status", "CONFIRMED")).status()).isEqualTo(400);
        assertThat(call("POST", "/shop-orders/mine/" + n + "/returns", token, Map.of("items",
                List.of(Map.of("itemId", placed.data().at("/items/0/id").asString(), "qty", 1)), "reason", "Too big")).status())
                .isEqualTo(400);
        call("PATCH", "/shop-orders/" + n + "/status", admin, Map.of("status", "DELIVERED"));
        Reply paid = call("PATCH", "/shop-orders/" + n + "/payment", admin, Map.of("paymentStatus", "PAID"));
        assertThat(paid.data().at("/paymentStatus").asString()).isEqualTo("PAID");
        assertThat(paid.data().at("/trackingNumber").asString()).isEqualTo("DHL-1");
        assertThat(paid.data().at("/canReturn").asBoolean()).isTrue();

        // Returns: qty capped by what is left.
        String item = placed.data().at("/items/0/id").asString();
        assertThat(call("POST", "/shop-orders/mine/" + n + "/returns", token,
                Map.of("items", List.of(Map.of("itemId", item, "qty", 4)), "reason", "Too big")).status()).isEqualTo(400);
        Reply ret = call("POST", "/shop-orders/mine/" + n + "/returns", token,
                Map.of("items", List.of(Map.of("itemId", item, "qty", 2)), "reason", "Too big"));
        assertThat(ret.status()).as(ret.body()).isEqualTo(201);
        assertThat(ret.data().at("/items/0/returnedQty").asInt()).isEqualTo(2);
        String returnId = ret.data().at("/returns/0/id").asString();
        assertThat(call("GET", "/shop-order-returns", admin, null).data().size()).isEqualTo(1);
        assertThat(call("PATCH", "/shop-order-returns/" + returnId, admin, Map.of("status", "REFUNDED")).status()).isEqualTo(400);
        Reply approved = call("PATCH", "/shop-order-returns/" + returnId, admin, Map.of("status", "APPROVED"));
        assertThat(approved.data().at("/returns/0/status").asString()).isEqualTo("APPROVED");
        assertThat(approved.data().at("/events").size()).isGreaterThanOrEqualTo(5);

        // Admin writes land in the audit log; customer actions do not.
        String auditor = token(platformUser("AUDIT_VIEW"));
        assertThat(call("GET", "/audit-log", admin, null).status()).isEqualTo(403);
        Reply log = call("GET", "/audit-log?resource=shop-orders", auditor, null);
        assertThat(log.status()).as(log.body()).isEqualTo(200);
        assertThat(log.data().at("/0/method").asString()).isEqualTo("PATCH");
        assertThat(log.data().at("/0/path").asString()).contains("/shop-orders/" + n + "/");
        for (JsonNode e : log.data()) assertThat(e.at("/path").asString()).doesNotContain("/mine/");
    }

    @Test
    void townHallBoardsAndReportsUseShopOrders() throws Exception {
        assertThat(call("POST", "/public/published-styles/920001/views", null, null).status()).isEqualTo(204);
        call("POST", "/public/published-styles/920001/views", null, null);
        Reply placed = call("POST", "/public/shop-orders", null, order("b@example.test", null, "COD", line("White", "S", 2)));
        assertThat(placed.status()).as(placed.body()).isEqualTo(201);

        String reports = token(platformUser("REPORT_VIEW"));
        Reply boards = call("GET", "/reports/town-hall/boards?style=920001", reports, null);
        assertThat(boards.status()).as(boards.body()).isEqualTo(200);
        JsonNode article = boards.data().at("/articleInfo");
        assertThat(article.at("/articleNumber").asString()).isEqualTo("920001");
        assertThat(article.at("/rows").size()).isEqualTo(2);
        assertThat(article.at("/rows/0/numberOfViewers").asLong()).isEqualTo(2);
        assertThat(article.at("/rows/0/successAmount").asLong()).isEqualTo(2);
        JsonNode pipe = boards.data().at("/orderPipeline/0");
        assertThat(pipe.at("/dailyOrderList").asString()).isEqualTo(placed.data().at("/number").asString());
        assertThat(pipe.at("/store").asString()).isEqualTo("progress");

        JsonNode recent = call("GET", "/reports/dashboard/recent-orders", reports, null).data();
        assertThat(recent.at("/0/id").asString()).isEqualTo(placed.data().at("/number").asString());
        JsonNode best = call("GET", "/reports/dashboard/best-selling", reports, null).data();
        List<String> names = new java.util.ArrayList<>();
        best.forEach(b -> names.add(b.at("/name").asString()));
        assertThat(names).contains("Classic Tee");
    }
}
