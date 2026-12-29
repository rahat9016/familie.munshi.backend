package com.familiemunshi.plm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class MaterialApiTest extends PlmApiTestBase {

    private String admin;
    private String viewer;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM cell_comments");
        jdbcTemplate.update("DELETE FROM attachments");
        jdbcTemplate.update("DELETE FROM materials");
        admin = token(platformUser("MATERIAL_VIEW", "MATERIAL_CREATE", "MATERIAL_UPDATE", "MATERIAL_DELETE"));
        viewer = token(platformUser("MATERIAL_VIEW"));
        when(fileStorageService.uploadFile(any())).thenAnswer(i -> "private/" + UUID.randomUUID() + ".pdf");
        when(fileStorageService.getPublicUrl(anyString())).thenAnswer(i -> "https://minio.test/b/" + i.getArgument(0) + "?s=1");
    }

    @Test
    void taxonomyIsSeededAndEditable() throws Exception {
        JsonNode classes = call("GET", "/material-classes", viewer, null).data();
        assertThat(classes.size()).isGreaterThan(50);
        assertThat(call("GET", "/material-sub-classes", viewer, null).data().size()).isGreaterThan(100);

        Reply cls = call("POST", "/material-classes", admin, Map.of("materialType", "Fabric", "name", "Spacer"));
        assertThat(cls.status()).as(cls.body()).isEqualTo(201);
        assertThat(call("POST", "/material-classes", admin, Map.of("materialType", "Fabric", "name", "woven")).status())
                .isEqualTo(409);
        String classId = cls.data().at("/id").asString();
        Reply sub = call("POST", "/material-sub-classes", admin, Map.of("classId", classId, "name", "3D Mesh"));
        assertThat(sub.status()).isEqualTo(201);
        assertThat(call("POST", "/material-sub-classes", admin, Map.of("classId", UUID.randomUUID(), "name", "x"))
                .status()).isEqualTo(404);
        assertThat(call("DELETE", "/material-classes/" + classId, admin, null).status()).isEqualTo(200);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM material_sub_classes WHERE class_id = ?::uuid",
                Integer.class, classId)).isZero();
    }

    @Test
    void materialsDetailsImagesNestedListsDocumentsAndComments() throws Exception {
        Reply created = call("POST", "/materials", admin, Map.of("material", "Cotton Jersey 180gsm",
                "materialType", "Fabric", "materialClass", "Circular Knit", "materialSubClass", "Jersey",
                "codePrefix", "FA-CK", "isSustainable", true,
                "details", Map.of("weight", "180", "okForColorSpecification", true)));
        assertThat(created.status()).as(created.body()).isEqualTo(201);
        JsonNode m = created.data();
        String id = m.at("/id").asString();
        assertThat(m.at("/code").asString()).matches("FA-CK-\\d{7}");
        assertThat(m.at("/weight").asString()).isEqualTo("180");
        assertThat(m.at("/okForColorSpecification").asBoolean()).isTrue();
        assertThat(m.at("/isActive").asBoolean()).isTrue();
        assertThat(m.at("/approvalState").asString()).isEqualTo("Draft");
        assertThat(m.at("/createdBy").asString()).isEqualTo("Test User");
        assertThat(call("POST", "/materials", admin, Map.of("material", "x", "materialType", "Fabric",
                "codePrefix", "bad prefix")).status()).isEqualTo(400);
        assertThat(call("POST", "/materials", viewer, Map.of("material", "x", "materialType", "Fabric")).status())
                .isEqualTo(403);

        // details merge; reserved keys rejected
        String key = "public/plm/images/" + UUID.randomUUID() + ".webp";
        JsonNode patched = call("PATCH", "/materials/" + id, admin, Map.of(
                "details", Map.of("yarnCount", "30"),
                "images", List.of(key),
                "coloredMaterials", List.of(Map.of("id", "cw1", "name", "Dark silver", "active", true,
                        "image", "https://minio.test/b/" + key + "?s=9")),
                "materialSizes", List.of(Map.of("id", "s1", "size", "#3", "sortOrder", 1)))).data();
        assertThat(patched.at("/weight").asString()).isEqualTo("180");
        assertThat(patched.at("/yarnCount").asString()).isEqualTo("30");
        assertThat(patched.at("/images/0/id").asString()).isEqualTo(key);
        assertThat(patched.at("/image").asString()).contains(key);
        assertThat(patched.at("/coloredMaterials/0/image").asString()).contains(key);
        assertThat(patched.at("/materialSizes/0/sortOrder").asInt()).isEqualTo(1);
        assertThat(call("PATCH", "/materials/" + id, admin, Map.of("details", Map.of("code", "HACK"))).status())
                .isEqualTo(400);
        assertThat(call("PATCH", "/materials/" + id, admin, Map.of("details", Map.of("x", Map.of("a", 1)))).status())
                .isEqualTo(400);
        assertThat(call("PATCH", "/materials/" + id, admin, Map.of("coloredMaterials", List.of(Map.of("name", "no id"))))
                .status()).isEqualTo(400);

        Reply doc = upload("/attachments/MATERIAL/" + id, admin, "datasheet.pdf", "application/pdf", "x".getBytes());
        assertThat(doc.status()).as(doc.body()).isEqualTo(201);
        assertThat(call("PUT", "/cell-comments/MATERIAL/" + id + "/material", admin, Map.of("html", "ok", "color", ""))
                .status()).isEqualTo(200);
        JsonNode got = call("GET", "/materials/" + id, viewer, null).data();
        assertThat(got.at("/documents/0/type").asString()).isEqualTo("application/pdf");
        assertThat(got.at("/cellComments/material/html").asString()).isEqualTo("ok");

        assertThat(call("DELETE", "/materials/" + id, admin, null).status()).isEqualTo(200);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM attachments", Integer.class)).isZero();
    }
}
