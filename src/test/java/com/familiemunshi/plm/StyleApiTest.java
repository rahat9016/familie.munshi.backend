package com.familiemunshi.plm;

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

class StyleApiTest extends PlmApiTestBase {

    private String admin;
    private String viewer;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM styles");
        admin = token(platformUser("STYLE_VIEW", "STYLE_CREATE", "STYLE_UPDATE", "STYLE_DELETE"));
        viewer = token(platformUser("STYLE_VIEW"));
        when(fileStorageService.getPublicUrl(anyString())).thenAnswer(i -> "https://minio.test/b/" + i.getArgument(0) + "?sig=" + UUID.randomUUID());
    }

    @Test
    void createPropertiesWorkflowAndDelete() throws Exception {
        Reply created = call("POST", "/styles", admin, Map.of("styleType", "Apparel", "seasonId", "2027-main",
                "departmentId", "women", "categoryId", "t-shirts", "categoryName", "T-Shirt", "carryOver", true,
                "classification", List.of(Map.of("level", "GROUP", "id", "1", "name", "Clothing"))));
        assertThat(created.status()).as(created.body()).isEqualTo(201);
        String code = created.data().at("/code").asString();
        assertThat(code).matches("\\d{6}");
        assertThat(created.data().at("/promoteStatus").asString()).isEqualTo("Concept");
        assertThat(call("POST", "/styles", admin, Map.of("code", code)).status()).isEqualTo(409);
        assertThat(call("POST", "/styles", viewer, Map.of()).status()).isEqualTo(403);

        String key = "public/plm/images/" + UUID.randomUUID() + ".webp";
        Map<String, Object> props = new HashMap<>();
        props.put("fit", "Regular");
        props.put("imageSets", List.of(Map.of("id", "s1", "media", List.of(
                Map.of("kind", "image", "src", "https://minio.test/b/" + key + "?sig=old"),
                Map.of("kind", "video", "src", "video:abc")))));
        JsonNode patched = call("PATCH", "/styles/" + code, admin, Map.of("properties", props,
                "promoteStatus", "Proto Ex")).data();
        assertThat(patched.at("/properties/fit").asString()).isEqualTo("Regular");
        assertThat(patched.at("/properties/imageSets/0/media/0/src").asString()).contains(key).doesNotContain("sig=old");
        assertThat(patched.at("/properties/imageSets/0/media/1/src").asString()).isEqualTo("video:abc");
        assertThat(patched.at("/promoteStatus").asString()).isEqualTo("Proto Ex");
        assertThat(jdbcTemplate.queryForObject("SELECT properties->'imageSets'->0->'media'->0->>'src' FROM styles",
                String.class)).isEqualTo("plm-image:" + key);

        Map<String, Object> removeFit = new HashMap<>();
        removeFit.put("fit", null);
        removeFit.put("handfeel", "Soft");
        JsonNode merged = call("PATCH", "/styles/" + code, admin, Map.of("properties", removeFit)).data();
        assertThat(merged.at("/properties/fit").isMissingNode()).isTrue();
        assertThat(merged.at("/properties/handfeel").asString()).isEqualTo("Soft");
        assertThat(call("PATCH", "/styles/" + code, admin, Map.of("properties", Map.of("bad key", 1))).status()).isEqualTo(400);
        assertThat(call("PATCH", "/styles/" + code, admin, Map.of("promoteStatus", "Shipped")).status()).isEqualTo(400);
        assertThat(call("PATCH", "/styles/" + code, admin, Map.of("properties",
                Map.of("picture", "data:image/png;base64,AAAA"))).status()).isEqualTo(400);

        assertThat(call("GET", "/styles", viewer, null).data().size()).isEqualTo(1);
        assertThat(call("DELETE", "/styles/" + code, admin, null).status()).isEqualTo(200);
        assertThat(call("GET", "/styles/" + code, viewer, null).status()).isEqualTo(404);
    }

    @Test
    void sectionsAreVersionedAndQueryable() throws Exception {
        String a = call("POST", "/styles", admin, Map.of("code", "900001")).data().at("/code").asString();
        String b = call("POST", "/styles", admin, Map.of("code", "900002")).data().at("/code").asString();

        List<Map<String, Object>> skus = List.of(Map.of("id", "k1", "styleSku", "900001-0100-M",
                "variantProduction", "P-77", "variantSample", "S-77"));
        Reply saved = call("PUT", "/styles/" + a + "/sections/styleSkus", admin, Map.of("data", skus, "version", 0));
        assertThat(saved.status()).as(saved.body()).isEqualTo(200);
        assertThat(saved.data().at("/version").asInt()).isEqualTo(1);
        // stale version -> 409
        assertThat(call("PUT", "/styles/" + a + "/sections/styleSkus", admin, Map.of("data", skus, "version", 0))
                .status()).isEqualTo(409);
        assertThat(call("PUT", "/styles/" + a + "/sections/styleSkus", admin, Map.of("data", skus, "version", 1))
                .data().at("/version").asInt()).isEqualTo(2);
        assertThat(call("PUT", "/styles/" + a + "/sections/nope", admin, Map.of("data", List.of(), "version", 0))
                .status()).isEqualTo(400);
        assertThat(call("PUT", "/styles/" + a + "/sections/samples", admin, Map.of("data", "text", "version", 0))
                .status()).isEqualTo(400);
        assertThat(call("PUT", "/styles/" + a + "/sections/samples", viewer, Map.of("data", List.of(), "version", 0))
                .status()).isEqualTo(403);

        call("PUT", "/styles/" + a + "/sections/sizeCharts", admin, Map.of("data", List.of(Map.of("id", "c1")), "version", 0));
        call("PUT", "/styles/" + b + "/sections/sizeCharts", admin, Map.of("data", List.of(Map.of("id", "c2")), "version", 0));
        call("PUT", "/styles/" + b + "/sections/salesContract", admin, Map.of("data", Map.of("terms", "FOB"), "version", 0));

        JsonNode ws = call("GET", "/styles/" + a + "/workspace", viewer, null).data();
        assertThat(ws.at("/sections/styleSkus/data/0/variantProduction").asString()).isEqualTo("P-77");
        assertThat(ws.at("/sections/styleSkus/version").asInt()).isEqualTo(2);
        assertThat(ws.at("/sections/samples").isMissingNode()).isTrue();

        JsonNode many = call("GET", "/styles/workspaces?styles=" + a + "," + b + ",404404", viewer, null).data();
        assertThat(many.size()).isEqualTo(2);
        assertThat(many.findValues("code").stream().map(JsonNode::asString).toList()).containsExactlyInAnyOrder(a, b);

        assertThat(call("GET", "/style-sections/sizeCharts", viewer, null).data().size()).isEqualTo(2);
        JsonNode onlyB = call("GET", "/style-sections/sizeCharts?styles=" + b, viewer, null).data();
        assertThat(onlyB.size()).isEqualTo(1);
        assertThat(onlyB.at("/0/style").asString()).isEqualTo(b);

        JsonNode hit = call("GET", "/styles/skus/lookup?code=S-77", viewer, null).data();
        assertThat(hit.at("/articleId").asString()).isEqualTo(a);
        assertThat(hit.at("/sku/id").asString()).isEqualTo("k1");
        assertThat(call("GET", "/styles/skus/lookup?code=none", viewer, null).data().isNull()).isTrue();

        assertThat(call("DELETE", "/styles/" + a, admin, null).status()).isEqualTo(200);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM style_sections", Integer.class)).isEqualTo(2);
    }
}
