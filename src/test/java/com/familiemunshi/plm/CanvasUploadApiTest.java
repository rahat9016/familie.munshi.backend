package com.familiemunshi.plm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class CanvasUploadApiTest extends PlmApiTestBase {

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM canvas_uploads");
        when(fileStorageService.getPublicUrl(anyString())).thenAnswer(i -> "https://minio.test/b/" + i.getArgument(0));
    }

    private static String image() {
        return "https://minio.test/b/public/plm/images/" + UUID.randomUUID() + ".webp";
    }

    @Test
    void eachUserKeepsOwnNewest40() throws Exception {
        String me = token(platformUser("STYLE_VIEW"));
        String other = token(platformUser("STYLE_VIEW"));

        String first = image();
        Reply r = call("POST", "/canvas-uploads", me, Map.of("image", first));
        assertThat(r.status()).as(r.body()).isEqualTo(201);
        for (int i = 0; i < 40; i++) call("POST", "/canvas-uploads", me, Map.of("image", image()));
        JsonNode mine = call("GET", "/canvas-uploads", me, null).data();
        assertThat(mine.size()).isEqualTo(40);
        assertThat(mine.findValuesAsString("url")).doesNotContain(first);

        assertThat(call("GET", "/canvas-uploads", other, null).data().size()).isZero();
        String id = mine.at("/0/id").asString();
        assertThat(call("DELETE", "/canvas-uploads/" + id, other, null).status()).isEqualTo(404);
        assertThat(call("DELETE", "/canvas-uploads/" + id, me, null).data().size()).isEqualTo(39);
        assertThat(call("POST", "/canvas-uploads", me, Map.of("image", "data:image/png;base64,AAAA")).status()).isEqualTo(400);
        assertThat(call("GET", "/canvas-uploads", token(platformUser("BOX_VIEW")), null).status()).isEqualTo(403);
    }
}
