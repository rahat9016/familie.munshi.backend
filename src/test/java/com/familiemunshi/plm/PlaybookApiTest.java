package com.familiemunshi.plm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class PlaybookApiTest extends PlmApiTestBase {

    private String admin;
    private String viewer;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM cell_comments");
        jdbcTemplate.update("DELETE FROM time_schedules");
        jdbcTemplate.update("DELETE FROM playbook_options");
        admin = token(platformUser("PLAYBOOK_VIEW", "PLAYBOOK_CREATE", "PLAYBOOK_UPDATE", "PLAYBOOK_DELETE"));
        viewer = token(platformUser("PLAYBOOK_VIEW"));
        when(fileStorageService.getPublicUrl(anyString())).thenAnswer(i -> "https://minio.test/b/" + i.getArgument(0));
    }

    @Test
    void timeSchedulesDatesValidationAndComments() throws Exception {
        Reply created = call("POST", "/time-schedules", admin, Map.of("name", "January 2027 (701)",
                "collectionType", "Main Collection", "quarter", "Q1",
                "dates", Map.of("preBriefing", "2026-03-02", "review", "")));
        assertThat(created.status()).as(created.body()).isEqualTo(201);
        JsonNode s = created.data();
        String id = s.at("/id").asString();
        assertThat(s.at("/dates/preBriefing").asString()).isEqualTo("2026-03-02");
        assertThat(call("POST", "/time-schedules", admin, Map.of("name", "january 2027 (701)",
                "collectionType", "NOOS")).status()).isEqualTo(409);
        assertThat(call("PATCH", "/time-schedules/" + id, admin, Map.of("dates", Map.of("review", "02.03.2026"))).status())
                .isEqualTo(400);
        assertThat(call("PATCH", "/time-schedules/" + id, admin, Map.of("quarter", "Q5")).status()).isEqualTo(400);
        JsonNode patched = call("PATCH", "/time-schedules/" + id, admin, Map.of("description", "Spring drop")).data();
        assertThat(patched.at("/description").asString()).isEqualTo("Spring drop");
        assertThat(patched.at("/dates/preBriefing").asString()).isEqualTo("2026-03-02");
        assertThat(call("PUT", "/cell-comments/TIME_SCHEDULE/" + id + "/name", admin, Map.of("html", "x", "color", ""))
                .status()).isEqualTo(200);
        assertThat(call("GET", "/time-schedules", viewer, null).data().get(0).at("/cellComments/name/html").asString())
                .isEqualTo("x");
        assertThat(call("DELETE", "/time-schedules/" + id, viewer, null).status()).isEqualTo(403);
        assertThat(call("DELETE", "/time-schedules/" + id, admin, null).status()).isEqualTo(200);
    }

    @Test
    void optionsUniquePerTypeWithImages() throws Exception {
        String key = "public/plm/images/" + UUID.randomUUID() + ".webp";
        Reply created = call("POST", "/playbook-options", admin, Map.of("name", "Slim", "type", "Fit",
                "applicationArea", "Style", "images", List.of("https://minio.test/b/" + key + "?sig=1", key)));
        assertThat(created.status()).as(created.body()).isEqualTo(201);
        assertThat(created.data().at("/images")).hasSize(1);
        assertThat(created.data().at("/images/0").asString()).endsWith(key);
        call("POST", "/playbook-options", admin, Map.of("name", "Slim", "type", "Leg", "applicationArea", "Style"));
        assertThat(call("POST", "/playbook-options", admin, Map.of("name", "SLIM", "type", "fit",
                "applicationArea", "Style")).status()).isEqualTo(409);
        assertThat(call("POST", "/playbook-options", admin, Map.of("name", "x", "type", "Fit",
                "applicationArea", "Shop")).status()).isEqualTo(400);
        assertThat(call("GET", "/playbook-options", viewer, null).data()).hasSize(2);
    }
}
