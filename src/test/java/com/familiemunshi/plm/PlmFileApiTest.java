package com.familiemunshi.plm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class PlmFileApiTest extends PlmApiTestBase {

    private String editor;
    private String viewer;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM plm_files");
        editor = token(platformUser("STYLE_VIEW", "STYLE_UPDATE"));
        viewer = token(platformUser("STYLE_VIEW"));
        when(fileStorageService.uploadFile(any())).thenAnswer(i -> "private/" + UUID.randomUUID());
        when(fileStorageService.downloadFile(anyString()))
                .thenAnswer(i -> new ByteArrayInputStream("PNGDATA".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void putGetReplaceDelete() throws Exception {
        String id = "IMG-M3X2-AB12CD";
        Reply put = upload("PUT", "/plm-files/" + id, editor, "full.png", "image/png", "PNGDATA".getBytes());
        assertThat(put.status()).as(put.body()).isEqualTo(200);
        assertThat(put.data().at("/size").asLong()).isEqualTo(7);
        assertThat(upload("PUT", "/plm-files/" + id, viewer, "x.png", "image/png", "x".getBytes()).status()).isEqualTo(403);
        assertThat(upload("PUT", "/plm-files/bad%20id", editor, "x.png", "image/png", "x".getBytes()).status()).isEqualTo(400);

        HttpResponse<byte[]> got = download("/plm-files/" + id + "/content", viewer);
        assertThat(got.statusCode()).isEqualTo(200);
        assertThat(got.headers().firstValue("Content-Type")).contains("image/png");
        assertThat(new String(got.body(), StandardCharsets.UTF_8)).isEqualTo("PNGDATA");

        // replace keeps one row; scripts are never served as such
        upload("PUT", "/plm-files/" + id, editor, "page.html", "text/html", "PNGDATA".getBytes());
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM plm_files", Integer.class)).isEqualTo(1);
        assertThat(download("/plm-files/" + id + "/content", viewer).headers().firstValue("Content-Type"))
                .contains("application/octet-stream");

        assertThat(call("DELETE", "/plm-files/" + id, editor, null).status()).isEqualTo(200);
        assertThat(download("/plm-files/" + id + "/content", viewer).statusCode()).isEqualTo(404);
        assertThat(call("DELETE", "/plm-files/" + id, editor, null).status()).isEqualTo(200);
    }
}
