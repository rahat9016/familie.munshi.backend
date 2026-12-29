package com.familiemunshi.plm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class CommerceApiTest extends PlmApiTestBase {

    private String admin;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM teamwear_orders");
        jdbcTemplate.update("DELETE FROM plm_files");
        jdbcTemplate.update("DELETE FROM styles");
        admin = token(platformUser("STYLE_VIEW", "STYLE_CREATE", "STYLE_UPDATE"));
        when(fileStorageService.uploadFile(any())).thenAnswer(i -> "private/" + UUID.randomUUID());
        when(fileStorageService.downloadFile(anyString())).thenAnswer(i -> new ByteArrayInputStream("VID".getBytes()));
        when(fileStorageService.getPublicUrl(anyString())).thenAnswer(i -> "https://minio.test/b/" + i.getArgument(0));
    }

    private Map<String, Object> order(int qty) {
        return Map.of("targetDate", "2027-03-01",
                "customer", Map.of("name", "Club FC", "email", "club@example.com", "contactNumber", "123"),
                "lines", List.of(Map.of("articleId", "910001", "colorway", "0100", "size", "M", "qty", qty, "price", 9.5)));
    }

    @Test
    void publishedStylesArePublicWithReferencedFilesOnly() throws Exception {
        call("POST", "/styles", admin, Map.of("code", "910001"));
        upload("PUT", "/plm-files/VID-1", admin, "v.mp4", "video/mp4", "VID".getBytes());
        upload("PUT", "/plm-files/SECRET-1", admin, "s.pdf", "application/pdf", "VID".getBytes());
        Reply pub = call("PUT", "/published-styles/910001", admin, Map.of("data", Map.of("title", "Tee",
                "colors", List.of(Map.of("code", "0100", "media", List.of("video:VID-1"))))));
        assertThat(pub.status()).as(pub.body()).isEqualTo(200);
        assertThat(call("PUT", "/published-styles/404404", admin, Map.of("data", Map.of())).status()).isEqualTo(404);

        JsonNode list = call("GET", "/public/published-styles", null, null).data();
        assertThat(list.size()).isEqualTo(1);
        assertThat(list.at("/0/number").asString()).isEqualTo("910001");
        assertThat(list.at("/0/colors/0/media/0").asString()).isEqualTo("video:910001/VID-1");
        assertThat(download("/public/published-styles/910001/files/VID-1", null).statusCode()).isEqualTo(200);
        assertThat(download("/public/published-styles/910001/files/SECRET-1", null).statusCode()).isEqualTo(404);
        assertThat(call("PUT", "/published-styles/910001", null, Map.of("data", Map.of())).status()).isIn(401, 403);

        assertThat(call("DELETE", "/published-styles/910001", admin, null).status()).isEqualTo(200);
        assertThat(call("GET", "/public/published-styles", null, null).data().size()).isZero();
    }

    @Test
    void teamwearOrdersKeepStylePosInStep() throws Exception {
        call("POST", "/styles", admin, Map.of("code", "910001"));
        Reply placed = call("POST", "/public/teamwear-orders", null, order(12));
        assertThat(placed.status()).as(placed.body()).isEqualTo(201);
        String number = placed.data().at("/number").asString();
        assertThat(number).matches("TW-[A-Z0-9]{10}");
        assertThat(call("POST", "/public/teamwear-orders", null, Map.of("customer", Map.of("name", "x", "email", "x@y.z"),
                "lines", List.of(Map.of("articleId", "999999", "colorway", "1", "size", "M", "qty", 1, "price", 1)))).status())
                .isEqualTo(400);

        JsonNode pos = call("GET", "/styles/910001/workspace", admin, null).data().at("/sections/pos/data");
        assertThat(pos.size()).isEqualTo(1);
        assertThat(pos.at("/0/orderQty").asInt()).isEqualTo(12);
        assertThat(pos.at("/0/lines/0100|M").asInt()).isEqualTo(12);
        assertThat(pos.at("/0/customerNumber").asString()).isEqualTo("1");
        assertThat(pos.at("/0/po").asString()).isEqualTo("1");

        // a second order of the same customer keeps the customer number
        call("POST", "/public/teamwear-orders", null, order(3));
        JsonNode two = call("GET", "/styles/910001/workspace", admin, null).data().at("/sections/pos/data");
        assertThat(two.size()).isEqualTo(2);
        assertThat(two.at("/1/customerNumber").asString()).isEqualTo("1");
        assertThat(two.at("/1/po").asString()).isEqualTo("2");

        JsonNode found = call("POST", "/public/teamwear-orders/lookup", null, Map.of("orders",
                List.of(Map.of("number", number, "email", "CLUB@example.com"), Map.of("number", number, "email", "no@x.y")))).data();
        assertThat(found.size()).isEqualTo(1);

        assertThat(call("POST", "/public/teamwear-orders/" + number + "/cancel", null, Map.of("email", "no@x.y")).status())
                .isEqualTo(404);
        assertThat(call("POST", "/public/teamwear-orders/" + number + "/cancel", null, Map.of("email", "club@example.com"))
                .data().at("/status").asString()).isEqualTo("CANCELLED");
        JsonNode afterCancel = call("GET", "/styles/910001/workspace", admin, null).data().at("/sections/pos/data");
        assertThat(afterCancel.at("/0/cancelled").asBoolean()).isTrue();
        assertThat(call("GET", "/styles/910001/workspace", admin, null).data().at("/sections/pos/version").asInt()).isEqualTo(3);

        assertThat(call("GET", "/teamwear-orders", admin, null).data().size()).isEqualTo(2);
        assertThat(call("GET", "/teamwear-orders", null, null).status()).isIn(401, 403);
    }
}
