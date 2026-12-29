package com.familiemunshi.plm;

import com.familiemunshi.common.component.GoogleTokenVerifier;
import com.familiemunshi.common.service.FileStorageService;
import com.familiemunshi.common.utils.JwtUtil;
import com.familiemunshi.jpa.daos.PermissionDao;
import com.familiemunshi.jpa.daos.RoleDao;
import com.familiemunshi.jpa.daos.UserDao;
import com.familiemunshi.jpa.daos.UserPlatformRoleDao;
import com.familiemunshi.jpa.repositories.PermissionRepository;
import com.familiemunshi.jpa.repositories.RoleRepository;
import com.familiemunshi.jpa.repositories.UserPlatformRoleRepository;
import com.familiemunshi.jpa.repositories.UserRepository;
import com.familiemunshi.service.enums.RoleScope;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/**
 * Real HTTP against the full app and one shared PostgreSQL container for all
 * PLM module API tests. File storage is mocked.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "jwt.secret=dGVzdC1vbmx5LXNlY3JldC1rZXktMzItYnl0ZXMtbG9uZyEh",
        "branch-admin.email-domain=example.test",
        "branch-admin.common-password=test-password-123",
        "storage.type=none",
        "spring.flyway.baseline-on-migrate=false"
})
public abstract class PlmApiTestBase {

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @MockitoBean
    protected FileStorageService fileStorageService;

    @MockitoBean
    protected GoogleTokenVerifier googleTokenVerifier;

    @LocalServerPort
    protected int port;

    @Autowired protected JwtUtil jwtUtil;
    @Autowired protected JdbcTemplate jdbcTemplate;
    @Autowired protected UserRepository userRepository;
    @Autowired protected RoleRepository roleRepository;
    @Autowired protected PermissionRepository permissionRepository;
    @Autowired protected UserPlatformRoleRepository userPlatformRoleRepository;

    protected final JsonMapper json = new JsonMapper();
    private final HttpClient http = HttpClient.newHttpClient();

    protected record Reply(int status, String body, JsonNode json) {
        public JsonNode data() {
            return json.at("/data");
        }
    }

    protected UserDao platformUser(String... codes) {
        UserDao user = userRepository.save(UserDao.builder()
                .firstName("Test").lastName("User").email(UUID.randomUUID() + "@example.test")
                .password("x").salt("x").build());
        RoleDao role = roleRepository.save(RoleDao.builder()
                .name("PLATFORM " + UUID.randomUUID()).scope(RoleScope.PLATFORM)
                .permissions(new HashSet<PermissionDao>(permissionRepository.findAllByNameIn(List.of(codes))))
                .build());
        userPlatformRoleRepository.save(UserPlatformRoleDao.builder().user(user).role(role).build());
        return user;
    }

    protected String token(UserDao user) {
        return jwtUtil.generateUserToken(user.getId(), user.getEmail());
    }

    protected Reply call(String method, String path, String token, Object body) throws Exception {
        String payload = body == null ? null : (body instanceof String s ? s : json.writeValueAsString(body));
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + path))
                .header("Content-Type", "application/json")
                .method(method, payload == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(payload));
        if (token != null) request.header("Authorization", "Bearer " + token);
        return send(request.build());
    }

    protected Reply upload(String path, String token, String filename, String contentType, byte[] content)
            throws Exception {
        return upload("POST", path, token, filename, contentType, content);
    }

    protected Reply upload(String method, String path, String token, String filename, String contentType,
                           byte[] content) throws Exception {
        String boundary = "----plm" + UUID.randomUUID();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + filename
                + "\"\r\nContent-Type: " + contentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(content);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + path))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .method(method, HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()));
        if (token != null) request.header("Authorization", "Bearer " + token);
        return send(request.build());
    }

    /** Multipart with text fields plus one file part named {@code partName}. */
    protected Reply multipart(String path, String token, java.util.Map<String, String> fields, String partName,
                              String filename, String contentType, byte[] content) throws Exception {
        String boundary = "----plm" + UUID.randomUUID();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (var f : fields.entrySet()) {
            out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + f.getKey() + "\"\r\n\r\n"
                    + f.getValue() + "\r\n").getBytes(StandardCharsets.UTF_8));
        }
        out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + partName + "\"; filename=\"" + filename
                + "\"\r\nContent-Type: " + contentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(content);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + path))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()));
        if (token != null) request.header("Authorization", "Bearer " + token);
        return send(request.build());
    }

    /** Raw GET for binary endpoints. */
    protected HttpResponse<byte[]> download(String path, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + path)).GET();
        if (token != null) request.header("Authorization", "Bearer " + token);
        return http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private Reply send(HttpRequest request) throws Exception {
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        String body = response.body();
        JsonNode node = body == null || body.isBlank() ? json.createObjectNode() : json.readTree(body);
        return new Reply(response.statusCode(), body, node);
    }
}
