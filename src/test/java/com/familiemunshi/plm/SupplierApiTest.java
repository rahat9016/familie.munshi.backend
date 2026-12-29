package com.familiemunshi.plm;

import com.familiemunshi.jpa.daos.UserDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class SupplierApiTest extends PlmApiTestBase {

    private static final String ALL_CODES[] = {
            "SUPPLIER_CREATE", "SUPPLIER_VIEW", "SUPPLIER_LIST_VIEW", "SUPPLIER_UPDATE", "SUPPLIER_DELETE",
            "SUPPLIER_BANK_VIEW", "SUPPLIER_BANK_UPDATE"};

    private String admin;
    private String viewer;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM cell_comments");
        jdbcTemplate.update("DELETE FROM suppliers");
        admin = token(platformUser(ALL_CODES));
        viewer = token(platformUser("SUPPLIER_VIEW", "SUPPLIER_LIST_VIEW"));
        when(fileStorageService.uploadFile(any())).thenAnswer(i -> "private/" + java.util.UUID.randomUUID() + ".pdf");
        when(fileStorageService.getPresignedUrl(anyString(), anyInt())).thenReturn("https://files.test/signed");
    }

    private JsonNode create(String name) throws Exception {
        Reply r = call("POST", "/suppliers", admin, Map.of("name", name, "email", "sales@" + name.length() + ".test"));
        assertThat(r.status()).as(r.body()).isEqualTo(201);
        return r.data();
    }

    @Test
    void createListUpdateAndDelete() throws Exception {
        JsonNode first = create("Hangzhou HS Fashion");
        JsonNode second = create("Square Textiles");

        assertThat(first.at("/code").asString()).matches("\\d{7}");
        assertThat(Long.parseLong(second.at("/code").asString()))
                .isEqualTo(Long.parseLong(first.at("/code").asString()) + 1);
        assertThat(first.at("/state").asString()).isEqualTo("PENDING");
        assertThat(first.at("/isSupplier").asBoolean()).isTrue();
        assertThat(first.at("/createdBy").asString()).isEqualTo("Test User");

        // duplicate name (case-insensitive) → 409
        assertThat(call("POST", "/suppliers", admin, Map.of("name", "square textiles")).status()).isEqualTo(409);

        // newest on top
        JsonNode all = call("GET", "/suppliers/all", viewer, null).data();
        assertThat(all).hasSize(2);
        assertThat(all.get(0).at("/name").asString()).isEqualTo("Square Textiles");

        // search + paging
        Reply page = call("GET", "/suppliers?search=hangzhou&page=1&size=10", viewer, null);
        assertThat(page.data()).hasSize(1);
        assertThat(page.json().at("/meta/totalRecords").asInt()).isEqualTo(1);

        String id = first.at("/id").asString();
        Reply patched = call("PATCH", "/suppliers/" + id, admin, Map.of(
                "state", "APPROVED", "commission", 2.5, "minOrderQuantity", 300, "isAgent", true,
                "country", "China", "typeOfProduct", "Garment, Denim", "email", ""));
        assertThat(patched.status()).as(patched.body()).isEqualTo(200);
        assertThat(patched.data().at("/state").asString()).isEqualTo("APPROVED");
        assertThat(patched.data().at("/commission").decimalValue()).isEqualByComparingTo("2.50");
        assertThat(patched.data().at("/isAgent").asBoolean()).isTrue();
        assertThat(patched.data().at("/email").asString()).isEmpty();

        assertThat(call("PATCH", "/suppliers/" + id, admin, Map.of("commission", 120)).status()).isEqualTo(400);
        assertThat(call("PATCH", "/suppliers/" + id, admin, Map.of("state", "NOPE")).status()).isEqualTo(400);
        assertThat(call("PATCH", "/suppliers/" + id, viewer, Map.of("country", "X")).status()).isEqualTo(403);

        // reorder: first back on top
        List<String> ids = List.of(id, second.at("/id").asString());
        assertThat(call("PUT", "/suppliers/order", admin, Map.of("ids", ids)).status()).isEqualTo(200);
        assertThat(call("GET", "/suppliers/all", viewer, null).data().get(0).at("/id").asString()).isEqualTo(id);
        assertThat(call("PUT", "/suppliers/order", admin, Map.of("ids", List.of(id))).status()).isEqualTo(400);

        assertThat(call("DELETE", "/suppliers/" + id, viewer, null).status()).isEqualTo(403);
        assertThat(call("DELETE", "/suppliers/" + id, admin, null).status()).isEqualTo(200);
        assertThat(call("GET", "/suppliers/" + id, admin, null).status()).isEqualTo(404);
        assertThat(call("GET", "/suppliers/all", null, null).status()).isEqualTo(401);
    }

    @Test
    void bankAccountIsEncryptedAndNeedsBankPermission() throws Exception {
        String id = create("Bank Factory").at("/id").asString();
        Reply saved = call("PUT", "/suppliers/" + id + "/bank-account", admin, Map.of(
                "accountHolder", "Bank Factory Ltd", "accountNumber", "123456789",
                "bankName", "HSBC", "iban", "de89 3704 0044 0532 0130 00", "swift", "cobadeffxxx"));
        assertThat(saved.status()).as(saved.body()).isEqualTo(200);
        assertThat(saved.data().at("/iban").asString()).isEqualTo("DE89370400440532013000");
        assertThat(saved.data().at("/savedBy").asString()).isEqualTo("Test User");

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT account_number_enc, iban_enc FROM supplier_bank_accounts WHERE supplier_id = ?::uuid", id);
        assertThat(row.get("account_number_enc").toString()).doesNotContain("123456789");
        assertThat(row.get("iban_enc").toString()).doesNotContain("DE89");

        assertThat(call("GET", "/suppliers/" + id, admin, null).data().at("/accountInfo/accountNumber").asString())
                .isEqualTo("123456789");
        assertThat(call("GET", "/suppliers/" + id, viewer, null).data().at("/accountInfo").isNull()).isTrue();
        assertThat(call("GET", "/suppliers/" + id + "/bank-account", viewer, null).status()).isEqualTo(403);
        assertThat(call("PUT", "/suppliers/" + id + "/bank-account", admin, Map.of("iban", "bad")).status())
                .isEqualTo(400);
    }

    @Test
    void documentsUploadRenameReorderDelete() throws Exception {
        String id = create("Doc Factory").at("/id").asString();
        String base = "/suppliers/" + id + "/documents";

        List<String> docIds = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            Reply r = upload(base, admin, "audit.pdf", "application/pdf", "%PDF-1.4".getBytes());
            assertThat(r.status()).as(r.body()).isEqualTo(201);
            docIds.add(r.data().at("/id").asString());
        }
        JsonNode docs = call("GET", base, viewer, null).data();
        assertThat(docs).hasSize(2);
        assertThat(docs.get(1).at("/file/name").asString()).isEqualTo("audit (2).pdf");
        assertThat(docs.get(0).at("/url").asString()).isEqualTo("https://files.test/signed");
        assertThat(docs.get(0).at("/file/size").asLong()).isEqualTo(8);

        assertThat(call("PATCH", base + "/" + docIds.get(1), admin, Map.of("name", "audit.pdf")).status())
                .isEqualTo(409);
        assertThat(call("PATCH", base + "/" + docIds.get(1), admin, Map.of("name", "price-list.pdf")).status())
                .isEqualTo(200);

        Reply reordered = call("PUT", base + "/order", admin, Map.of("ids", List.of(docIds.get(1), docIds.get(0))));
        assertThat(reordered.data().get(0).at("/file/name").asString()).isEqualTo("price-list.pdf");

        assertThat(docs.get(0).at("/file/type").asString()).isEqualTo("PDF");

        // File body streams through the API with a safe content type.
        when(fileStorageService.downloadFile(anyString()))
                .thenAnswer(i -> new java.io.ByteArrayInputStream("%PDF-1.4".getBytes()));
        var pdf = raw(base + "/" + docIds.get(0) + "/content", viewer);
        assertThat(pdf.statusCode()).isEqualTo(200);
        assertThat(new String(pdf.body())).isEqualTo("%PDF-1.4");
        assertThat(pdf.headers().firstValue("Content-Type")).hasValue("application/pdf");
        assertThat(pdf.headers().firstValue("Content-Disposition").orElse("")).startsWith("attachment");
        assertThat(pdf.headers().firstValue("X-Content-Type-Options")).hasValue("nosniff");

        String spoofed = upload(base, admin, "note.txt", "text/html", "<script>".getBytes()).data().at("/id").asString();
        assertThat(raw(base + "/" + spoofed + "/content", viewer).headers().firstValue("Content-Type"))
                .hasValue("application/octet-stream");
        assertThat(raw(base + "/" + spoofed + "/content", null).statusCode()).isEqualTo(401);
        assertThat(call("DELETE", base + "/" + spoofed, admin, null).status()).isEqualTo(200);

        assertThat(upload(base, viewer, "x.pdf", "application/pdf", "x".getBytes()).status()).isEqualTo(403);
        assertThat(call("DELETE", base + "/" + docIds.get(0), admin, null).status()).isEqualTo(200);
        assertThat(call("GET", "/suppliers/" + id, admin, null).data().at("/documents")).hasSize(1);
    }

    @Test
    void cellCommentsAreSanitizedAndShownOnRows() throws Exception {
        String id = create("Comment Factory").at("/id").asString();
        String path = "/cell-comments/SUPPLIER/" + id + "/name";

        Reply saved = call("PUT", path, admin, Map.of(
                "html", "<p>Check <b>MOQ</b><script>alert(1)</script></p>", "color", "#dbeafe"));
        assertThat(saved.status()).as(saved.body()).isEqualTo(200);
        assertThat(saved.data().at("/html").asString()).contains("<b>MOQ</b>").doesNotContain("script");
        assertThat(saved.data().at("/color").asString()).isEqualTo("#DBEAFE");

        JsonNode row = call("GET", "/suppliers/all", viewer, null).data().get(0);
        assertThat(row.at("/cellComments/name/html").asString()).contains("MOQ");

        assertThat(call("PUT", path, viewer, Map.of("html", "x", "color", "")).status()).isEqualTo(403);
        assertThat(call("PUT", path, admin, Map.of("html", "x", "color", "red")).status()).isEqualTo(400);
        assertThat(call("PUT", "/cell-comments/NOPE/" + id + "/name", admin, Map.of("html", "x")).status())
                .isEqualTo(400);
        assertThat(call("PUT", "/cell-comments/SUPPLIER/" + java.util.UUID.randomUUID() + "/name", admin,
                Map.of("html", "x")).status()).isEqualTo(404);

        // empty text + no color clears it
        assertThat(call("PUT", path, admin, Map.of("html", "<p> </p>", "color", "")).data().isNull()).isTrue();
        assertThat(call("GET", "/suppliers/all", viewer, null).data().get(0).at("/cellComments").size()).isZero();
    }

    private java.net.http.HttpResponse<byte[]> raw(String path, String token) throws Exception {
        var request = java.net.http.HttpRequest.newBuilder(
                java.net.URI.create("http://localhost:" + port + "/api/v1" + path)).GET();
        if (token != null) request.header("Authorization", "Bearer " + token);
        return java.net.http.HttpClient.newHttpClient()
                .send(request.build(), java.net.http.HttpResponse.BodyHandlers.ofByteArray());
    }
}
