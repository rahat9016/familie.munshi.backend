package com.familiemunshi.plm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

class SizeLibraryApiTest extends PlmApiTestBase {

    private static final String IMAGE_KEY = "public/plm/images/" + UUID.randomUUID() + ".png";

    private String admin;
    private String viewer;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM cell_comments");
        jdbcTemplate.update("DELETE FROM attachments");
        jdbcTemplate.update("DELETE FROM size_chart_templates");
        jdbcTemplate.update("DELETE FROM size_ranges");
        jdbcTemplate.update("DELETE FROM sizes");
        jdbcTemplate.update("DELETE FROM poms");
        admin = token(platformUser("SIZE_CHART_VIEW", "SIZE_CHART_CREATE", "SIZE_CHART_UPDATE", "SIZE_CHART_DELETE"));
        viewer = token(platformUser("SIZE_CHART_VIEW"));
        when(fileStorageService.uploadFile(any())).thenAnswer(i -> "private/" + UUID.randomUUID() + ".pdf");
        when(fileStorageService.uploadPublicFile(any(), eq("plm/images"))).thenReturn(IMAGE_KEY);
        when(fileStorageService.getPublicUrl(anyString()))
                .thenAnswer(i -> "https://minio.test/bucket/" + i.getArgument(0) + "?X-Amz-Signature=abc");
    }

    private JsonNode post(String path, Object body) throws Exception {
        Reply r = call("POST", path, admin, body);
        assertThat(r.status()).as(r.body()).isEqualTo(201);
        return r.data();
    }

    @Test
    void sizesCrudUniquenessOrderAndPermissions() throws Exception {
        JsonNode m = post("/sizes", Map.of("name", "M", "dimensionType", "Size",
                "sizeTypes", Map.of("D", "48", "US", " ", "UK", "38"), "priceTag", true));
        assertThat(m.at("/sizeTypes").properties()).hasSize(2);
        assertThat(m.at("/sizeTypes/D").asString()).isEqualTo("48");
        JsonNode l = post("/sizes", Map.of("name", "32", "dimensionType", "Length"));
        // Same name in the other dimension is fine, same dimension is a conflict.
        post("/sizes", Map.of("name", "M", "dimensionType", "Length"));
        assertThat(call("POST", "/sizes", admin, Map.of("name", "m", "dimensionType", "Size")).status()).isEqualTo(409);
        assertThat(call("POST", "/sizes", admin, Map.of("name", "X", "dimensionType", "Width")).status()).isEqualTo(400);
        assertThat(call("POST", "/sizes", admin, Map.of("name", "X", "dimensionType", "Size",
                "sizeTypes", Map.of("XX", "1"))).status()).isEqualTo(400);

        Reply patched = call("PATCH", "/sizes/" + m.at("/id").asString(), admin, Map.of("priceTag", false));
        assertThat(patched.data().at("/priceTag").asBoolean()).isFalse();
        assertThat(patched.data().at("/name").asString()).isEqualTo("M");

        JsonNode list = call("GET", "/sizes", viewer, null).data();
        assertThat(list).hasSize(3);
        List<String> reversed = List.of(list.get(2).at("/id").asString(), list.get(1).at("/id").asString(),
                list.get(0).at("/id").asString());
        assertThat(call("PUT", "/sizes/order", admin, Map.of("ids", reversed)).data().get(0).at("/id").asString())
                .isEqualTo(reversed.get(0));
        assertThat(call("PUT", "/sizes/order", admin, Map.of("ids", reversed.subList(0, 1))).status()).isEqualTo(400);

        assertThat(call("POST", "/sizes", viewer, Map.of("name", "S", "dimensionType", "Size")).status()).isEqualTo(403);
        assertThat(call("DELETE", "/sizes/" + l.at("/id").asString(), viewer, null).status()).isEqualTo(403);
        assertThat(call("DELETE", "/sizes/" + l.at("/id").asString(), admin, null).status()).isEqualTo(200);
        assertThat(call("GET", "/sizes", null, null).status()).isEqualTo(401);
    }

    @Test
    void sizeRangesJsonFieldsApprovalDuplicateAndDelete() throws Exception {
        JsonNode range = post("/size-ranges", Map.of("name", "Men Jeans"));
        String id = range.at("/id").asString();
        assertThat(range.at("/dimensional").isNull()).isTrue();
        assertThat(range.at("/selection/Size")).isEmpty();

        Map<String, Object> patch = new HashMap<>();
        patch.put("dimensional", 2);
        patch.put("selection", Map.of("Size", List.of("30", "31", "30"), "Length", List.of("32")));
        patch.put("enabledCells", List.of("30|32", "31|32"));
        patch.put("rows", List.of(Map.of("id", "r1", "label", "32", "aiConnect", true, "values", Map.of("30", "1.5"))));
        patch.put("approvedSizes", List.of("30 / 32", "31 / 32"));
        patch.put("image", "https://minio.test/bucket/" + IMAGE_KEY + "?X-Amz-Signature=old");
        JsonNode saved = call("PATCH", "/size-ranges/" + id, admin, patch).data();
        assertThat(saved.at("/dimensional").asInt()).isEqualTo(2);
        assertThat(saved.at("/selection/Size")).hasSize(2);
        assertThat(saved.at("/rows/0/values/30").asString()).isEqualTo("1.5");
        assertThat(saved.at("/approvedAt").isNull()).isFalse();
        assertThat(saved.at("/image").asString()).contains(IMAGE_KEY).contains("Signature=abc");
        assertThat(jdbcTemplate.queryForObject("SELECT image_key FROM size_ranges WHERE id = ?::uuid", String.class, id))
                .isEqualTo(IMAGE_KEY);

        assertThat(call("PATCH", "/size-ranges/" + id, admin, Map.of("image", "data:image/png;base64,AAAA")).status())
                .isEqualTo(400);
        assertThat(call("PATCH", "/size-ranges/" + id, admin, Map.of("dimensional", 0)).data().at("/dimensional").isNull())
                .isTrue();
        assertThat(call("PATCH", "/size-ranges/" + id, admin, Map.of("rows", List.of(
                Map.of("id", "a"), Map.of("id", "a")))).status()).isEqualTo(400);

        Reply copy = call("POST", "/size-ranges/" + id + "/duplicate", admin, null);
        assertThat(copy.status()).isEqualTo(201);
        assertThat(copy.data().at("/name").asString()).isEqualTo("Men Jeans (copy)");
        assertThat(call("POST", "/size-ranges/" + id + "/duplicate", admin, null).data().at("/name").asString())
                .isEqualTo("Men Jeans (copy 2)");

        post("/size-chart-templates", Map.of("name", "T-1", "sizeRangeId", id));
        assertThat(call("DELETE", "/size-ranges/" + id, admin, null).status()).isEqualTo(409);
        assertThat(call("DELETE", "/size-ranges/" + copy.data().at("/id").asString(), admin, null).status()).isEqualTo(200);
    }

    @Test
    void pomsImagesAndComments() throws Exception {
        Reply upload = upload("/plm-images", admin, "sketch.png", "image/png", new byte[]{1, 2, 3});
        assertThat(upload.status()).as(upload.body()).isEqualTo(201);
        assertThat(upload.data().at("/key").asString()).isEqualTo(IMAGE_KEY);
        String url = upload.data().at("/url").asString();
        assertThat(upload("/plm-images", viewer, "sketch.png", "image/png", new byte[]{1}).status()).isEqualTo(403);

        JsonNode pom = post("/poms", Map.of("code", "0037", "description", "Chest width", "image", url));
        String id = pom.at("/id").asString();
        assertThat(pom.at("/active").asBoolean()).isTrue();
        assertThat(pom.at("/image").asString()).contains(IMAGE_KEY);
        assertThat(call("POST", "/poms", admin, Map.of("code", "0037")).status()).isEqualTo(409);
        assertThat(call("PATCH", "/poms/" + id, admin, Map.of("image", "")).data().at("/image").asString()).isEmpty();

        assertThat(call("PUT", "/cell-comments/POM/" + id + "/description", admin,
                Map.of("html", "<b>check</b>", "color", "#ffee00")).status()).isEqualTo(200);
        assertThat(call("PUT", "/cell-comments/POM/" + id + "/description", viewer,
                Map.of("html", "x", "color", "")).status()).isEqualTo(403);
        assertThat(call("GET", "/poms", viewer, null).data().get(0).at("/cellComments/description/color").asString())
                .isEqualTo("#FFEE00");
        assertThat(call("DELETE", "/poms/" + id, admin, null).status()).isEqualTo(200);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM cell_comments", Integer.class)).isZero();
    }

    @Test
    void templatesRowsCommentsDocumentsAndDuplicate() throws Exception {
        String rangeId = post("/size-ranges", Map.of("name", "Tops")).at("/id").asString();
        JsonNode t = post("/size-chart-templates", Map.of("name", "130-GP-000", "sizeRangeId", rangeId,
                "division", "Men", "info", Map.of("designer", "Ana")));
        String id = t.at("/id").asString();
        assertThat(t.at("/status").asString()).isEqualTo("Draft");
        assertThat(t.at("/info/designer").asString()).isEqualTo("Ana");
        assertThat(call("POST", "/size-chart-templates", admin, Map.of("name", "x", "sizeRangeId", UUID.randomUUID()))
                .status()).isEqualTo(404);
        assertThat(call("PATCH", "/size-chart-templates/" + id, admin, Map.of("status", "Done")).status()).isEqualTo(400);

        List<Map<String, Object>> rows = List.of(
                Map.of("id", "row-1", "kind", "pom", "pomCode", "0037", "description", "Chest",
                        "values", Map.of("M", "54.5"), "autoGraded", true),
                Map.of("id", "row-2", "kind", "divider", "description", "Lower body"));
        JsonNode saved = call("PATCH", "/size-chart-templates/" + id, admin,
                Map.of("rows", rows, "status", "In Review")).data();
        assertThat(saved.at("/rows")).hasSize(2);
        assertThat(saved.at("/rows/0/values/M").asString()).isEqualTo("54.5");
        assertThat(saved.at("/rows/1/kind").asString()).isEqualTo("divider");

        // Measurement cell comments are keyed by row id and pruned with their row.
        assertThat(call("PUT", "/cell-comments/SIZE_CHART_TEMPLATE/" + id + "/size:M?rowKey=row-1", admin,
                Map.of("html", "too wide", "color", "")).status()).isEqualTo(200);
        assertThat(call("PUT", "/cell-comments/SIZE_CHART_TEMPLATE/" + id + "/name", admin,
                Map.of("html", "row note", "color", "")).status()).isEqualTo(200);
        JsonNode got = call("GET", "/size-chart-templates/" + id, viewer, null).data();
        assertThat(got.at("/rows/0/cellComments/size:M/html").asString()).isEqualTo("too wide");
        assertThat(got.at("/cellComments/name/html").asString()).isEqualTo("row note");
        call("PATCH", "/size-chart-templates/" + id, admin, Map.of("rows", List.of(rows.get(1))));
        got = call("GET", "/size-chart-templates/" + id, viewer, null).data();
        assertThat(got.at("/rows")).hasSize(1);
        assertThat(got.at("/cellComments/name/html").asString()).isEqualTo("row note");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM cell_comments WHERE row_key <> ''", Integer.class))
                .isZero();

        // Documents: same name with revise=true is the next version.
        String docs = "/attachments/SIZE_CHART_TEMPLATE/" + id;
        Reply first = upload(docs + "?revise=true", admin, "grade.rul", "application/octet-stream", "v1".getBytes());
        assertThat(first.status()).as(first.body()).isEqualTo(201);
        assertThat(first.data().at("/type").asString()).isEqualTo("RUL");
        Reply second = upload(docs + "?revise=true", admin, "grade.rul", "application/octet-stream", "v2!".getBytes());
        assertThat(second.data().at("/id").asString()).isEqualTo(first.data().at("/id").asString());
        assertThat(second.data().at("/version").asInt()).isEqualTo(2);
        assertThat(second.data().at("/size").asLong()).isEqualTo(3);
        Reply third = upload(docs, admin, "grade.rul", "application/octet-stream", "x".getBytes());
        assertThat(third.data().at("/name").asString()).isEqualTo("grade (2).rul");
        String docId = first.data().at("/id").asString();
        assertThat(call("PATCH", docs + "/" + docId, admin, Map.of("description", "Base grading")).data()
                .at("/description").asString()).isEqualTo("Base grading");
        assertThat(call("PATCH", docs + "/" + docId, admin, Map.of("name", "grade (2).rul")).status()).isEqualTo(409);
        assertThat(upload(docs, viewer, "x.pdf", "application/pdf", "x".getBytes()).status()).isEqualTo(403);
        assertThat(call("GET", docs, viewer, null).data()).hasSize(2);
        assertThat(call("GET", "/size-chart-templates", viewer, null).data().get(0).at("/documents")).hasSize(2);
        assertThat(call("GET", "/attachments/SUPPLIER/" + id, viewer, null).status()).isEqualTo(403);
        assertThat(call("GET", "/attachments/POM/" + UUID.randomUUID(), viewer, null).status()).isEqualTo(404);

        Reply copy = call("POST", "/size-chart-templates/" + id + "/duplicate", admin, null);
        assertThat(copy.data().at("/status").asString()).isEqualTo("Draft");
        assertThat(copy.data().at("/documents")).isEmpty();
        assertThat(copy.data().at("/rows")).hasSize(1);

        assertThat(call("DELETE", "/size-chart-templates/" + id, admin, null).status()).isEqualTo(200);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM attachments", Integer.class)).isZero();
    }
}
