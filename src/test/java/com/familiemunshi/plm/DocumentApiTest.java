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

class DocumentApiTest extends PlmApiTestBase {

    private String admin;
    private String viewer;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM documents");
        jdbcTemplate.update("DELETE FROM plm_files");
        jdbcTemplate.update("DELETE FROM styles");
        admin = token(platformUser("DOCUMENT_VIEW", "DOCUMENT_CREATE", "DOCUMENT_UPDATE", "DOCUMENT_DELETE",
                "STYLE_VIEW", "STYLE_CREATE", "STYLE_UPDATE"));
        viewer = token(platformUser("DOCUMENT_VIEW"));
        when(fileStorageService.uploadFile(any())).thenAnswer(i -> "private/" + UUID.randomUUID());
        when(fileStorageService.getPublicUrl(anyString())).thenAnswer(i -> "https://minio.test/b/" + i.getArgument(0));
    }

    @Test
    void companyAndPersonnelDocuments() throws Exception {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), p = UUID.randomUUID();
        Reply created = call("POST", "/documents", admin, Map.of("id", a, "section", "company", "name", "Sample.pdf",
                "documentType", "General", "file", Map.of("name", "Sample.pdf", "type", "PDF", "size", 1200)));
        assertThat(created.status()).as(created.body()).isEqualTo(201);
        assertThat(created.data().at("/file/size").asLong()).isEqualTo(1200);
        assertThat(call("POST", "/documents", admin, Map.of("id", b, "section", "company", "name", "x",
                "documentType", "Training Certificate")).status()).isEqualTo(400);
        call("POST", "/documents", admin, Map.of("id", b, "section", "company", "name", "B", "documentType", "General"));
        assertThat(call("POST", "/documents", admin, Map.of("id", a, "section", "company", "name", "dup",
                "documentType", "General")).status()).isEqualTo(409);
        assertThat(call("POST", "/documents", viewer, Map.of("id", UUID.randomUUID(), "section", "company", "name", "v",
                "documentType", "General")).status()).isEqualTo(403);

        assertThat(call("POST", "/documents", admin, Map.of("id", p, "section", "personnel", "name", "Cert",
                "documentType", "Training Certificate", "personName", "Ana", "certificateNo", "C-1")).status()).isEqualTo(201);
        assertThat(call("POST", "/documents", admin, Map.of("id", UUID.randomUUID(), "section", "personnel", "name", "Cert2",
                "documentType", "Training Certificate", "certificateNo", "C-1")).status()).isEqualTo(409);

        String key = "public/plm/images/" + UUID.randomUUID() + ".webp";
        JsonNode patched = call("PATCH", "/documents/" + a, admin, Map.of("description", "how to", "image",
                "https://minio.test/b/" + key)).data();
        assertThat(patched.at("/image").asString()).contains(key);
        assertThat(call("PUT", "/cell-comments/DOCUMENT/" + a + "/name", admin, Map.of("html", "ok", "color", "")).status())
                .isEqualTo(200);

        assertThat(call("PUT", "/documents/order?section=company", admin, Map.of("ids", List.of(b, a))).status()).isEqualTo(200);
        JsonNode company = call("GET", "/documents?section=company", viewer, null).data();
        assertThat(company.at("/0/id").asString()).isEqualTo(b.toString());
        assertThat(company.at("/1/cellComments/name/html").asString()).isEqualTo("ok");
        assertThat(call("GET", "/documents?section=personnel", viewer, null).data().at("/0/personName").asString()).isEqualTo("Ana");

        upload("PUT", "/plm-files/document-file:" + a, admin, "f.pdf", "application/pdf", "PDF".getBytes());
        assertThat(call("DELETE", "/documents/" + a, admin, null).status()).isEqualTo(200);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM plm_files", Integer.class)).isZero();
        assertThat(call("GET", "/documents/" + a, viewer, null).status()).isEqualTo(404);
    }

    @Test
    void styleDocumentLookup() throws Exception {
        call("POST", "/styles", admin, Map.of("code", "920001"));
        call("PUT", "/styles/920001/sections/documents", admin, Map.of("version", 0, "data",
                List.of(Map.of("id", "sd-1", "name", "Tech pack.pdf"))));
        JsonNode hit = call("GET", "/styles/documents/sd-1", admin, null).data();
        assertThat(hit.at("/articleId").asString()).isEqualTo("920001");
        assertThat(hit.at("/document/name").asString()).isEqualTo("Tech pack.pdf");
        assertThat(call("GET", "/styles/documents/none", admin, null).data().isNull()).isTrue();
    }
}
