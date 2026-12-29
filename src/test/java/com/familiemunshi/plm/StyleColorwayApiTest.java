package com.familiemunshi.plm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StyleColorwayApiTest extends PlmApiTestBase {

    private String admin;
    private String viewer;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM style_colorways");
        jdbcTemplate.update("DELETE FROM colorways");
        jdbcTemplate.update("DELETE FROM styles");
        admin = token(platformUser("COLORWAY_LIST_VIEW", "COLORWAY_VIEW", "COLORWAY_CREATE", "COLORWAY_DELETE",
                "STYLE_VIEW", "STYLE_CREATE", "STYLE_UPDATE"));
        viewer = token(platformUser("STYLE_VIEW"));
    }

    private String colorway(String name) throws Exception {
        return call("POST", "/colorways", admin, Map.of("marketingName", name, "name", name)).data().at("/id").asString();
    }

    private static List<String> ids(JsonNode n) {
        List<String> out = new ArrayList<>();
        n.forEach(x -> out.add(x.asString()));
        return out;
    }

    @Test
    void mapReorderUnmap() throws Exception {
        call("POST", "/styles", admin, Map.of("code", "940001"));
        call("POST", "/styles", admin, Map.of("code", "940002"));
        String a = colorway("1015"), b = colorway("5027"), c = colorway("9000");

        Reply added = call("POST", "/styles/940001/colorways", admin, Map.of("colorwayIds", List.of(a, b, a)));
        assertThat(added.status()).as(added.body()).isEqualTo(200);
        assertThat(ids(added.data())).containsExactly(a, b);
        assertThat(ids(call("POST", "/styles/940001/colorways", admin, Map.of("colorwayIds", List.of(c, b))).data()))
                .containsExactly(a, b, c);
        assertThat(call("POST", "/styles/940001/colorways", admin, Map.of("colorwayIds", List.of(UUID.randomUUID())))
                .status()).isEqualTo(404);
        assertThat(call("POST", "/styles/940001/colorways", viewer, Map.of("colorwayIds", List.of(a))).status())
                .isEqualTo(403);

        assertThat(call("PUT", "/styles/940001/colorways/order", admin, Map.of("colorwayIds", List.of(c, a))).status())
                .isEqualTo(400);
        assertThat(ids(call("PUT", "/styles/940001/colorways/order", admin, Map.of("colorwayIds", List.of(c, a, b)))
                .data())).containsExactly(c, a, b);
        assertThat(ids(call("GET", "/styles/940001/colorways", viewer, null).data())).containsExactly(c, a, b);

        call("POST", "/styles/940002/colorways", admin, Map.of("colorwayIds", List.of(a)));
        JsonNode all = call("GET", "/style-colorways", viewer, null).data();
        assertThat(ids(all.at("/940001"))).containsExactly(c, a, b);
        assertThat(ids(all.at("/940002"))).containsExactly(a);
        assertThat(ids(call("GET", "/colorways/" + a + "/styles", viewer, null).data())).containsExactly("940001", "940002");

        assertThat(call("GET", "/colorways/all", viewer, null).data().size()).isEqualTo(3);

        JsonNode people = call("GET", "/people", viewer, null).data();
        assertThat(people.findValuesAsString("name")).contains("Test User");
        assertThat(call("GET", "/people", token(platformUser("BOX_VIEW")), null).status()).isEqualTo(403);

        assertThat(ids(call("DELETE", "/styles/940001/colorways/" + c, admin, null).data())).containsExactly(a, b);
        // deleting a colorway drops its links
        call("DELETE", "/colorways/" + a, admin, null);
        assertThat(ids(call("GET", "/styles/940001/colorways", viewer, null).data())).containsExactly(b);
        // deleting a style drops its links
        call("DELETE", "/styles/940002", admin, null);
        assertThat(call("GET", "/style-colorways", viewer, null).data().has("940002")).isFalse();
    }
}
