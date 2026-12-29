package com.familiemunshi.plm;

import com.familiemunshi.common.component.GoogleTokenVerifier.GoogleProfile;
import com.familiemunshi.jpa.daos.UserDao;
import com.familiemunshi.service.exceptions.InvalidCredentialsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Google sign-in, address book, careers, hero banners, media gallery, banner designs, action catalog. */
class WebsiteContentApiTest extends PlmApiTestBase {

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM careers");
        jdbcTemplate.update("DELETE FROM hero_banners");
        jdbcTemplate.update("DELETE FROM media_items");
        jdbcTemplate.update("DELETE FROM banner_designs");
        reset(fileStorageService, googleTokenVerifier);
        when(fileStorageService.getPublicUrl(anyString())).thenAnswer(i -> "https://minio.test/b/" + i.getArgument(0));
        when(fileStorageService.uploadPublicFile(any(MultipartFile.class), eq("cms/images")))
                .thenAnswer(i -> "public/cms/images/" + UUID.randomUUID() + ".png");
        when(fileStorageService.uploadFile(any(MultipartFile.class))).thenAnswer(i -> "private/" + UUID.randomUUID() + ".pdf");
        when(fileStorageService.downloadFile(anyString())).thenAnswer(i -> new ByteArrayInputStream("%PDF-1.4".getBytes()));
    }

    private UserDao customer() {
        return userRepository.save(UserDao.builder().firstName("Shop").lastName("Customer")
                .email(UUID.randomUUID() + "@example.test").password("x").salt("x").build());
    }

    @Test
    void googleSignInCreatesThenReusesCustomer() throws Exception {
        String email = "g-" + UUID.randomUUID() + "@gmail.test";
        when(googleTokenVerifier.verify("good")).thenReturn(new GoogleProfile(email, "Rahim", "Uddin", null));
        when(googleTokenVerifier.verify("bad")).thenThrow(new InvalidCredentialsException());

        Reply first = call("POST", "/auth/google", null, Map.of("token", "good"));
        assertThat(first.status()).as(first.body()).isEqualTo(200);
        assertThat(first.data().at("/accessToken").asString()).isNotBlank();
        Reply again = call("POST", "/auth/google", null, Map.of("token", "good"));
        assertThat(again.data().at("/id").asString()).isEqualTo(first.data().at("/id").asString());
        assertThat(jdbcTemplate.queryForObject("SELECT first_name FROM users WHERE email = ?", String.class, email))
                .isEqualTo("Rahim");

        Reply me = call("GET", "/users/me", first.data().at("/accessToken").asString(), null);
        assertThat(me.status()).as(me.body()).isEqualTo(200);
        assertThat(call("POST", "/auth/google", null, Map.of("token", "bad")).status()).isEqualTo(401);

        jdbcTemplate.update("UPDATE users SET is_active = false WHERE email = ?", email);
        assertThat(call("POST", "/auth/google", null, Map.of("token", "good")).status()).isEqualTo(401);
    }

    @Test
    void addressBookIsPrivateAndKeepsOneDefault() throws Exception {
        String me = token(customer());
        String other = token(customer());
        Map<String, Object> home = new HashMap<>(Map.of("firstName", "A", "lastName", "B", "phone", "01700000000",
                "country", "Bangladesh", "city", "Dhaka", "addressLine1", "Road 1", "addressType", "HOME"));

        Reply a = call("POST", "/addresses", me, home);
        assertThat(a.status()).as(a.body()).isEqualTo(201);
        assertThat(a.data().at("/isDefault").asBoolean()).isTrue();
        home.put("addressType", "OFFICE");
        Reply b = call("POST", "/addresses", me, home);
        assertThat(b.data().at("/isDefault").asBoolean()).isFalse();

        String bId = b.data().at("/id").asString();
        assertThat(call("PATCH", "/addresses/" + bId, me, Map.of("isDefault", true, "city", "Chattogram")).data()
                .at("/city").asString()).isEqualTo("Chattogram");
        JsonNode list = call("GET", "/addresses", me, null).data();
        assertThat(list.size()).isEqualTo(2);
        assertThat(list.at("/0/id").asString()).isEqualTo(bId);
        assertThat(list.at("/1/isDefault").asBoolean()).isFalse();

        assertThat(call("GET", "/addresses", other, null).data().size()).isZero();
        assertThat(call("PATCH", "/addresses/" + bId, other, Map.of("city", "X")).status()).isEqualTo(404);
        assertThat(call("DELETE", "/addresses/" + bId, other, null).status()).isEqualTo(404);
        assertThat(call("POST", "/addresses", me, Map.of("firstName", "x")).status()).isEqualTo(400);
        assertThat(call("GET", "/addresses", null, null).status()).isEqualTo(401);

        assertThat(call("DELETE", "/addresses/" + bId, me, null).status()).isEqualTo(200);
        assertThat(call("GET", "/addresses", me, null).data().at("/0/isDefault").asBoolean()).isTrue();
    }

    @Test
    void careersAdminPublicAndApplications() throws Exception {
        String admin = token(platformUser("CAREER_VIEW", "CAREER_CREATE", "CAREER_UPDATE", "CAREER_DELETE"));
        String viewer = token(platformUser("CAREER_VIEW"));

        Reply upload = upload("/cms-images", admin, "job.png", "image/png", new byte[]{1, 2, 3});
        assertThat(upload.status()).as(upload.body()).isEqualTo(201);
        Map<String, Object> job = new HashMap<>(Map.of("title", "Merchandiser", "salaryRange", "30,000 - 50,000 BDT",
                "description", "<p>Hello</p><script>alert(1)</script>", "vacancy", 2, "location", "Dhaka",
                "experience", "2 years", "deadline", LocalDate.now().plusDays(10).toString(), "status", true));
        job.put("image", upload.data().at("/url").asString());
        Reply created = call("POST", "/careers", admin, job);
        assertThat(created.status()).as(created.body()).isEqualTo(201);
        String id = created.data().at("/id").asString();
        assertThat(created.data().at("/description").asString()).doesNotContain("script");
        assertThat(created.data().at("/image").asString()).contains("public/cms/images/");
        assertThat(call("POST", "/careers", viewer, job).status()).isEqualTo(403);

        job.put("title", "Closed role");
        job.put("deadline", LocalDate.now().minusDays(1).toString());
        call("POST", "/careers", admin, job);
        job.put("title", "Draft role");
        job.put("deadline", LocalDate.now().plusDays(3).toString());
        job.put("status", false);
        call("POST", "/careers", admin, job);

        Reply page = call("GET", "/careers?page=1&limit=2", viewer, null);
        assertThat(page.json().at("/meta/totalRecords").asLong()).isEqualTo(3);
        assertThat(page.json().at("/data").size()).isEqualTo(2);
        assertThat(call("GET", "/careers?status=inactive", viewer, null).json().at("/data").size()).isEqualTo(1);

        JsonNode open = call("GET", "/public/careers", null, null).data();
        assertThat(open.size()).isEqualTo(1);
        assertThat(open.at("/0/title").asString()).isEqualTo("Merchandiser");

        Map<String, String> form = Map.of("name", "Karim", "email", "karim@example.test", "phone", "01800000000");
        Reply applied = multipart("/public/careers/" + id + "/apply", null, form, "resume", "cv.pdf", "application/pdf", "%PDF".getBytes());
        assertThat(applied.status()).as(applied.body()).isEqualTo(201);
        assertThat(multipart("/public/careers/" + id + "/apply", null, form, "resume", "cv.pdf", "application/pdf", "%PDF".getBytes())
                .status()).isEqualTo(400);
        assertThat(multipart("/public/careers/" + id + "/apply", null, Map.of("name", "X", "email", "x@example.test", "phone", "1"),
                "resume", "cv.exe", "application/octet-stream", new byte[]{1}).status()).isEqualTo(400);

        JsonNode applicants = call("GET", "/career-applicants?search=karim", viewer, null).json();
        assertThat(applicants.at("/meta/totalRecords").asLong()).isEqualTo(1);
        assertThat(applicants.at("/data/0/jobTitle").asString()).isEqualTo("Merchandiser");
        String applicantId = applicants.at("/data/0/id").asString();
        assertThat(download("/career-applicants/" + applicantId + "/resume", viewer).statusCode()).isEqualTo(200);
        assertThat(call("GET", "/careers/" + id, viewer, null).data().at("/applicants").asLong()).isEqualTo(1);

        assertThat(call("PATCH", "/careers/" + id, admin, Map.of("vacancy", 5)).data().at("/vacancy").asInt()).isEqualTo(5);
        assertThat(call("DELETE", "/careers/" + id, admin, null).status()).isEqualTo(200);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM career_applicants", Integer.class)).isZero();
        verify(fileStorageService, atLeastOnce()).deleteFile(startsWith("private/"));
    }

    @Test
    void heroMediaAndDesigns() throws Exception {
        String admin = token(platformUser("CMS_VIEW", "CMS_CREATE", "CMS_UPDATE", "CMS_DELETE"));

        Reply h1 = call("POST", "/hero-banners", admin, Map.of("title", "Summer", "ctaLabel", "Shop", "ctaHref", "/categories"));
        assertThat(h1.status()).as(h1.body()).isEqualTo(201);
        Reply h2 = call("POST", "/hero-banners", admin, Map.of("title", "Winter", "isActive", false));
        assertThat(call("POST", "/hero-banners", admin, Map.of("title", "Bad", "ctaHref", "javascript:alert(1)")).status())
                .isEqualTo(400);
        String id1 = h1.data().at("/id").asString();
        String id2 = h2.data().at("/id").asString();
        assertThat(call("PUT", "/hero-banners/order", admin, Map.of("ids", List.of(id2, id1))).data().at("/0/id").asString())
                .isEqualTo(id2);
        JsonNode pub = call("GET", "/public/hero-banners", null, null).data();
        assertThat(pub.size()).isEqualTo(1);
        assertThat(pub.at("/0/title").asString()).isEqualTo("Summer");

        Reply media = multipart("/media", admin, Map.of("name", "Look 1", "category", "product", "width", "800", "height", "600"),
                "file", "look.png", "image/png", new byte[]{1, 2});
        assertThat(media.status()).as(media.body()).isEqualTo(201);
        String url = media.data().at("/url").asString();
        assertThat(call("GET", "/media?category=product", admin, null).data().size()).isEqualTo(1);
        assertThat(call("GET", "/media?category=category", admin, null).data().size()).isZero();

        // The hero now shows the gallery picture, so deleting the gallery item keeps the file.
        call("PATCH", "/hero-banners/" + id1, admin, Map.of("image", url));
        call("DELETE", "/media/" + media.data().at("/id").asString(), admin, null);
        verify(fileStorageService, never()).deleteFile(anyString());
        call("DELETE", "/hero-banners/" + id1, admin, null);
        verify(fileStorageService).deleteFile(startsWith("public/cms/images/"));

        Reply design = call("POST", "/banner-designs", admin, Map.of("name", "Eid poster", "templateId", "poster-1",
                "textElements", List.of(Map.of("id", "t1", "content", "Eid Sale", "x", 10, "y", 20)),
                "images", Map.of()));
        assertThat(design.status()).as(design.body()).isEqualTo(201);
        String did = design.data().at("/id").asString();
        Reply renamed = call("PATCH", "/banner-designs/" + did, admin, Map.of("name", "Eid poster v2"));
        assertThat(renamed.data().at("/textElements/0/content").asString()).isEqualTo("Eid Sale");
        assertThat(call("GET", "/banner-designs", admin, null).data().size()).isEqualTo(1);
        assertThat(call("DELETE", "/banner-designs/" + did, admin, null).status()).isEqualTo(200);
        assertThat(call("GET", "/hero-banners", token(platformUser("STYLE_VIEW")), null).status()).isEqualTo(403);
    }

    @Test
    void actionCatalogComesFromPermissionCodes() throws Exception {
        JsonNode actions = call("GET", "/permissions/actions", token(platformUser("PERMISSION_READ")), null).data();
        assertThat(actions.findValuesAsString("key")).contains("CREATE", "VIEW", "LIST_VIEW", "DELETE");
        JsonNode create = actions.valueStream().filter(a -> a.at("/key").asString().equals("CREATE")).findFirst().orElseThrow();
        assertThat(create.at("/label").asString()).isEqualTo("Create");
        assertThat(create.at("/permissions").valueStream().map(JsonNode::asString).toList()).contains("CAREER_CREATE");
    }

    @Test
    void customerListsFollowTheAccount() throws Exception {
        String me = token(customer());
        String other = token(customer());
        assertThat(call("GET", "/me/lists/cart", null, null).status()).isEqualTo(401);
        assertThat(call("GET", "/me/lists/cart", me, null).data().size()).isZero();

        Reply cart = call("PUT", "/me/lists/cart", me, Map.of("items",
                List.of(Map.of("productId", "classic-tee", "quantity", 2, "selectedAttributes", Map.of("Size", "M")))));
        assertThat(cart.status()).as(cart.body()).isEqualTo(200);
        assertThat(call("GET", "/me/lists/cart", me, null).data().at("/0/quantity").asInt()).isEqualTo(2);
        assertThat(call("GET", "/me/lists/cart", other, null).data().size()).isZero();

        Reply wish = call("PUT", "/me/lists/wishlist", me, Map.of("items", List.of("a", "b", "a")));
        assertThat(wish.data().size()).isEqualTo(2);
        assertThat(call("PUT", "/me/lists/wishlist", me, Map.of("items", List.of(Map.of("x", 1)))).status()).isEqualTo(400);
        assertThat(call("PUT", "/me/lists/basket", me, Map.of("items", List.of())).status()).isEqualTo(400);
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.familiemunshi.service.CmsImageService cmsImages;

    @Test
    void nightlySweepDeletesOnlyUnusedUploads() throws Exception {
        jdbcTemplate.update("DELETE FROM cms_uploads");
        String admin = token(platformUser("CMS_VIEW", "CMS_CREATE", "CMS_UPDATE"));
        String used = upload("/cms-images", admin, "a.png", "image/png", new byte[]{1, 2, 3}).data().at("/key").asString();
        String unused = upload("/cms-images", admin, "b.png", "image/png", new byte[]{1, 2, 3}).data().at("/key").asString();
        Reply banner = call("POST", "/hero-banners", admin, Map.of("title", "Sale", "image", used));
        assertThat(banner.status()).as(banner.body()).isEqualTo(201);

        // Fresh uploads are left alone (the editor may still be open).
        assertThat(cmsImages.sweepUnusedUploads()).isZero();
        jdbcTemplate.update("UPDATE cms_uploads SET uploaded_at = now() - interval '2 days'");
        assertThat(cmsImages.sweepUnusedUploads()).isEqualTo(1);
        verify(fileStorageService).deleteFile(unused);
        verify(fileStorageService, never()).deleteFile(used);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM cms_uploads", Integer.class)).isZero();
    }

    @Test
    void browserDataBackupsAreStoredAndDownloadable() throws Exception {
        String admin = token(platformUser("DATA_BACKUP"));
        byte[] json = "{\"suppliers\":[]}".getBytes();
        Reply bad = multipart("/browser-data-backups", admin, Map.of("storageKey", "cart"), "file", "x.txt", "text/plain", json);
        assertThat(bad.status()).isEqualTo(400);
        Reply ok = multipart("/browser-data-backups", admin, Map.of("storageKey", "suppliers.v2"), "file", "x.txt", "text/plain", json);
        assertThat(ok.status()).as(ok.body()).isEqualTo(201);
        assertThat(ok.data().at("/module").asString()).isEqualTo("suppliers");
        assertThat(call("GET", "/browser-data-backups", admin, null).data().size()).isGreaterThanOrEqualTo(1);
        assertThat(download("/browser-data-backups/" + ok.data().at("/id").asString() + "/content", admin).statusCode()).isEqualTo(200);
        assertThat(call("GET", "/browser-data-backups", token(customer()), null).status()).isEqualTo(403);
    }
}
