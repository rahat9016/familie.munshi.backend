package com.familiemunshi.plm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ColorwayGridApiTest extends PlmApiTestBase {

    private String admin;
    private String viewer;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM cell_comments");
        jdbcTemplate.update("DELETE FROM colorways");
        admin = token(platformUser("COLORWAY_LIST_VIEW", "COLORWAY_VIEW", "COLORWAY_CREATE", "COLORWAY_UPDATE",
                "COLORWAY_DELETE"));
        viewer = token(platformUser("COLORWAY_LIST_VIEW", "COLORWAY_VIEW"));
    }

    private String create(String name) throws Exception {
        Reply r = call("POST", "/colorways", admin, Map.of("marketingName", name, "name", name));
        assertThat(r.status()).as(r.body()).isEqualTo(201);
        return r.data().at("/id").asString();
    }

    private List<String> names(String query) throws Exception {
        List<String> out = new ArrayList<>();
        for (JsonNode n : call("GET", "/colorways" + query, viewer, null).data()) out.add(n.at("/name").asString());
        return out;
    }

    @Test
    void newestFirstThenDragOrderAndComments() throws Exception {
        String a = create("A");
        String b = create("B");
        String c = create("C");
        assertThat(names("?size=10")).containsExactly("C", "B", "A");

        // drag on page 1 of size 2 (C, B) -> (B, C); A on page 2 stays last
        assertThat(call("PUT", "/colorways/order", admin, Map.of("ids", List.of(b, c))).status()).isEqualTo(200);
        assertThat(names("?size=10")).containsExactly("B", "C", "A");
        assertThat(call("PUT", "/colorways/order", admin, Map.of("ids", List.of(b, b))).status()).isEqualTo(400);
        assertThat(call("PUT", "/colorways/order", viewer, Map.of("ids", List.of(a))).status()).isEqualTo(403);

        String d = create("D");
        assertThat(names("?size=10")).first().isEqualTo("D");

        Reply put = call("PUT", "/cell-comments/COLORWAY/" + a + "/name", admin, Map.of("html", "check", "color", "#FF0000"));
        assertThat(put.status()).as(put.body()).isEqualTo(200);
        assertThat(call("PUT", "/cell-comments/COLORWAY/" + a + "/name", viewer, Map.of("html", "x", "color", ""))
                .status()).isEqualTo(403);
        JsonNode list = call("GET", "/colorways?size=10", viewer, null).data();
        JsonNode row = null;
        for (JsonNode n : list) if (n.at("/id").asString().equals(a)) row = n;
        assertThat(row.at("/cellComments/name/html").asString()).isEqualTo("check");
        assertThat(call("GET", "/colorways/" + a, viewer, null).data().at("/cellComments/name/color").asString())
                .isEqualTo("#FF0000");

        assertThat(call("DELETE", "/colorways/" + a, admin, null).status()).isEqualTo(200);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM cell_comments", Integer.class)).isZero();
        assertThat(d).isNotBlank();
    }
}
