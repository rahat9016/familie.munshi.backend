package com.familiemunshi.plm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CareLabelApiTest extends PlmApiTestBase {

    private String admin;
    private String viewer;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM cell_comments");
        jdbcTemplate.update("DELETE FROM care_labels");
        jdbcTemplate.update("DELETE FROM care_general_infos");
        jdbcTemplate.update("DELETE FROM care_languages");
        admin = token(platformUser("CARE_LABEL_VIEW", "CARE_LABEL_CREATE", "CARE_LABEL_UPDATE", "CARE_LABEL_DELETE"));
        viewer = token(platformUser("CARE_LABEL_VIEW"));
    }

    @Test
    void careLabelsCrudCodesTranslationsAndComments() throws Exception {
        Reply created = call("POST", "/care-labels", admin, Map.of("name", "Do not bleach", "careType", "Bleach",
                "purpose", "Icon", "symbol", "no", "german", "Nicht bleichen",
                "languages", List.of("German", "English", "French", "French"),
                "translations", Map.of("French", "Ne pas blanchir")));
        assertThat(created.status()).as(created.body()).isEqualTo(201);
        JsonNode label = created.data();
        String id = label.at("/id").asString();
        assertThat(label.at("/code").asString()).matches("\\d+");
        assertThat(label.at("/languages")).hasSize(3);
        assertThat(label.at("/translations/French").asString()).isEqualTo("Ne pas blanchir");
        assertThat(label.at("/active").asBoolean()).isTrue();
        assertThat(label.at("/modifiedAt").isNull()).isFalse();

        Reply second = call("POST", "/care-labels", admin, Map.of("name", "Wash 30", "careType", "Wash", "purpose", "Icon"));
        assertThat(Long.parseLong(second.data().at("/code").asString()))
                .isEqualTo(Long.parseLong(label.at("/code").asString()) + 1);
        assertThat(call("POST", "/care-labels", admin, Map.of("name", "do not BLEACH", "careType", "Bleach",
                "purpose", "Icon")).status()).isEqualTo(409);
        assertThat(call("POST", "/care-labels", admin, Map.of("name", "x", "careType", "Boil", "purpose", "Icon"))
                .status()).isEqualTo(400);
        assertThat(call("POST", "/care-labels", viewer, Map.of("name", "x", "careType", "Wash", "purpose", "Icon"))
                .status()).isEqualTo(403);

        assertThat(call("PATCH", "/care-labels/" + id, admin, Map.of("active", false)).data().at("/active").asBoolean())
                .isFalse();
        assertThat(call("PUT", "/cell-comments/CARE_LABEL/" + id + "/name", admin, Map.of("html", "check", "color", ""))
                .status()).isEqualTo(200);
        JsonNode list = call("GET", "/care-labels", viewer, null).data();
        assertThat(list).hasSize(2);
        assertThat(list.get(0).at("/cellComments/name/html").asString()).isEqualTo("check");

        List<String> reversed = List.of(list.get(1).at("/id").asString(), list.get(0).at("/id").asString());
        assertThat(call("PUT", "/care-labels/order", admin, Map.of("ids", reversed)).data().get(0).at("/id").asString())
                .isEqualTo(reversed.get(0));
        assertThat(call("DELETE", "/care-labels/" + id, admin, null).status()).isEqualTo(200);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM cell_comments", Integer.class)).isZero();
    }

    @Test
    void generalInfoAndLanguages() throws Exception {
        Reply first = call("POST", "/care-general-infos", admin, Map.of("name", "Made in Bangladesh", "infoType", "Origin",
                "purpose", "Text"));
        assertThat(first.status()).as(first.body()).isEqualTo(201);
        assertThat(first.data().at("/code").asString()).matches("G\\d{2,}");
        assertThat(call("POST", "/care-general-infos", admin, Map.of("name", "made in bangladesh", "purpose", "Text"))
                .status()).isEqualTo(409);
        assertThat(call("PATCH", "/care-general-infos/" + first.data().at("/id").asString(), admin,
                Map.of("infoType", "Country")).data().at("/infoType").asString()).isEqualTo("Country");

        assertThat(call("POST", "/care-languages", admin, Map.of("name", "Tamil")).data()).hasSize(1);
        assertThat(call("POST", "/care-languages", admin, Map.of("name", " tamil ")).data()).hasSize(1);
        assertThat(call("GET", "/care-languages", viewer, null).data().get(0).asString()).isEqualTo("Tamil");
        assertThat(call("POST", "/care-languages", viewer, Map.of("name", "Thai")).status()).isEqualTo(403);
    }
}
