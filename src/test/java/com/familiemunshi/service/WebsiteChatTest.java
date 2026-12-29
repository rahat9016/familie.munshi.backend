package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.TooManyRequestsException;
import com.familiemunshi.common.policy.PermissionPolicy;
import com.familiemunshi.common.service.FileStorageService;
import com.familiemunshi.common.utils.JwtUtil;
import com.familiemunshi.jpa.daos.*;
import com.familiemunshi.jpa.repositories.*;
import com.familiemunshi.service.entities.ChatVisitor;
import com.familiemunshi.service.entities.Notification;
import com.familiemunshi.service.entities.StartChat;
import com.familiemunshi.service.entities.StartedChat;
import com.familiemunshi.service.enums.NotificationType;
import com.familiemunshi.service.enums.RoleScope;
import com.familiemunshi.service.filters.FindAllNotificationsFilter;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.converter.StringMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Website visitor and staff talking over real HTTP and websocket connections. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "jwt.secret=dGVzdC1vbmx5LXNlY3JldC1rZXktMzItYnl0ZXMtbG9uZyEh",
        "branch-admin.email-domain=example.test",
        "branch-admin.common-password=test-password-123",
        "storage.type=none",
        "spring.flyway.baseline-on-migrate=false"
})
@Testcontainers
class WebsiteChatTest {

    private static final String CHATS = "/conversations";
    private static final String STAFF_CHATS = "/staff/conversations";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:16-alpine");

    @MockitoBean
    private FileStorageService fileStorageService;

    @LocalServerPort
    private int port;

    @Autowired private ChatService chatService;
    @Autowired private NotificationService notificationService;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PermissionRepository permissionRepository;
    @Autowired private UserBranchRoleRepository userBranchRoleRepository;
    @Autowired private UserBranchRepository userBranchRepository;
    @Autowired private UserPlatformRoleRepository userPlatformRoleRepository;

    private final JsonMapper json = new JsonMapper();
    private final List<StompSession> sessions = new ArrayList<>();

    private UserDao agent;
    private UserDao reader;
    private UserDao otherPlatformUser;
    private UserDao branchStaff;
    private UserDao superAdmin;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM chat_conversations"); // every HTTP test shares one IP
        jdbcTemplate.update("DELETE FROM notifications"); // chat notifications are visible to all chat staff
        agent = platformUser("CHAT_READ", "CHAT_REPLY");
        reader = platformUser("CHAT_READ");
        otherPlatformUser = platformUser("BRAND_VIEW");
        branchStaff = branchUser(branch(), "ORDER_READ", "CHAT_READ", "CHAT_REPLY");

        RoleDao role = roleRepository.findByNameIgnoreCaseAndScope("SYS_SUPER_ADMIN", RoleScope.PLATFORM)
                .orElseGet(() -> roleRepository.save(RoleDao.builder()
                        .name("SYS_SUPER_ADMIN").scope(RoleScope.PLATFORM).isSystem(true)
                        .permissions(permissions(PermissionPolicy.getPlatformPermissions())).build()));
        superAdmin = user();
        userPlatformRoleRepository.save(UserPlatformRoleDao.builder().user(superAdmin).role(role).build());
    }

    @AfterEach
    void tearDown() {
        sessions.stream().filter(StompSession::isConnected).forEach(StompSession::disconnect);
    }

    @Test
    void guestAndStaffTalkBothWaysInRealtime() throws Exception {
        BlockingQueue<String> staffInbox = subscribe(jwt(agent));
        BlockingQueue<String> adminInbox = subscribe(jwt(superAdmin));
        BlockingQueue<String> branchInbox = subscribe(jwt(branchStaff));
        BlockingQueue<String> noPermissionInbox = subscribe(jwt(otherPlatformUser));

        // Guest starts the chat without login
        Reply started = call("POST", CHATS, null, guestBody("Hello, is this in stock?"));
        assertThat(started.status).isEqualTo(201);
        assertThat(started.body).doesNotContain("ipAddress", "127.0.0.1");
        String id = started.data().at("/conversation/id").asString();
        String[] guest = {"X-Chat-Token", started.data().at("/chatToken").asString()};
        assertThat(next(staffInbox)).contains("Hello, is this in stock?", "VISITOR", "Anna Guest", id);
        assertThat(next(adminInbox)).contains("Hello, is this in stock?");

        // Staff answers, guest gets it live
        BlockingQueue<String> guestInbox = subscribe(guest);
        assertThat(call("POST", STAFF_CHATS + "/" + id + "/messages", jwt(agent), message("Yes it is")).status)
                .isEqualTo(201);
        assertThat(next(guestInbox)).contains("Yes it is", "STAFF").doesNotContain(agent.getEmail());

        // Guest answers back
        assertThat(call("POST", CHATS + "/" + id + "/messages", guest, message("Great, thanks")).status)
                .isEqualTo(201);
        assertThat(next(guestInbox)).contains("Great, thanks");
        assertThat(next(staffInbox)).contains("Yes it is");
        assertThat(next(staffInbox)).contains("Great, thanks");

        assertThat(branchInbox.poll(300, TimeUnit.MILLISECONDS)).isNull();
        assertThat(noPermissionInbox.poll(300, TimeUnit.MILLISECONDS)).isNull();

        // History survives a page reload
        Reply history = call("GET", CHATS + "/" + id + "/messages", guest, null);
        assertThat(history.data()).hasSize(3);
        assertThat(history.data().get(0).at("/body").asString()).isEqualTo("Great, thanks");
    }

    @Test
    void onlyPlatformRolesWithChatPermissionSeeChats() throws Exception {
        String id = call("POST", CHATS, null, guestBody("Hi"))
                .data().at("/conversation/id").asString();

        JsonNode chat = call("GET", STAFF_CHATS + "/" + id, jwt(agent), null).data();
        assertThat(chat.at("/name").asString()).isEqualTo("Anna Guest");
        assertThat(chat.at("/email").asString()).isEqualTo("anna@example.test");
        assertThat(chat.at("/phone").asString()).isEqualTo("+49123");
        assertThat(chat.at("/ipAddress").asString()).isIn("127.0.0.1", "0:0:0:0:0:0:0:1");
        assertThat(chat.at("/userAgent").asString()).isEqualTo("TestBrowser/1.0");
        assertThat(chat.at("/guest").asBoolean()).isTrue();

        assertThat(call("GET", STAFF_CHATS, jwt(agent), null).data()).hasSize(1);
        assertThat(call("GET", STAFF_CHATS + "?search=anna&status=OPEN", jwt(superAdmin), null).data()).hasSize(1);
        // A branch role never opens chats, even if it somehow holds the permission
        for (UserDao outsider : List.of(branchStaff, otherPlatformUser, user())) {
            assertThat(call("GET", STAFF_CHATS, jwt(outsider), null).status).isEqualTo(403);
            assertThat(call("GET", STAFF_CHATS + "/" + id, jwt(outsider), null).status).isEqualTo(403);
            assertThat(call("GET", STAFF_CHATS + "/" + id + "/messages", jwt(outsider), null).status).isEqualTo(403);
            assertThat(call("POST", STAFF_CHATS + "/" + id + "/messages", jwt(outsider), message("x")).status)
                    .isEqualTo(403);
        }
        assertThat(call("POST", STAFF_CHATS + "/" + id + "/messages", jwt(superAdmin), message("Hi")).status)
                .isEqualTo(201);
        assertThat(call("GET", STAFF_CHATS, null, null).status).isEqualTo(401);

        // Read-only staff can look but not answer or close
        assertThat(call("GET", STAFF_CHATS + "/" + id + "/messages", jwt(reader), null).status).isEqualTo(200);
        assertThat(call("POST", STAFF_CHATS + "/" + id + "/messages", jwt(reader), message("x")).status).isEqualTo(403);
        assertThat(call("PATCH", STAFF_CHATS + "/" + id + "/close", jwt(reader), null).status).isEqualTo(403);
    }

    @Test
    void loggedInVisitorUsesAccountInsteadOfForm() throws Exception {
        UserDao customer = user();
        BlockingQueue<String> inbox = subscribe(jwt(customer));

        Reply started = call("POST", CHATS, jwt(customer),
                "{\"name\":\"Fake\",\"email\":\"fake@example.test\",\"message\":\"Hi\"}");
        assertThat(started.status).isEqualTo(201);
        assertThat(started.data().at("/chatToken").isNull()).isTrue();
        String id = started.data().at("/conversation/id").asString();
        assertThat(next(inbox)).contains("Hi");

        JsonNode chat = call("GET", STAFF_CHATS + "/" + id, jwt(agent), null).data();
        assertThat(chat.at("/email").asString()).isEqualTo(customer.getEmail());
        assertThat(chat.at("/userId").asString()).isEqualTo(customer.getId().toString());

        call("POST", STAFF_CHATS + "/" + id + "/messages", jwt(agent), message("Welcome"));
        assertThat(next(inbox)).contains("Welcome");
        assertThat(chatNotifications(customer)).containsExactly("New reply to your chat");

        assertThat(call("GET", CHATS + "/mine", jwt(customer), null).data()).hasSize(1);
        assertThat(call("GET", CHATS + "/mine", null, null).status).isEqualTo(401);
        assertThat(call("GET", CHATS + "/" + id, jwt(user()), null).status).isEqualTo(404);
        assertThat(call("GET", CHATS + "/" + id, null, null).status).isEqualTo(404);
    }

    @Test
    void guestTokenOpensOnlyItsOwnChat() throws Exception {
        JsonNode first = call("POST", CHATS, null, guestBody("first")).data();
        JsonNode second = call("POST", CHATS, null, guestBody("second")).data();
        String secondPath = CHATS + "/" + second.at("/conversation/id").asString();
        String[] firstGuest = {"X-Chat-Token", first.at("/chatToken").asString()};

        assertThat(call("GET", secondPath, firstGuest, null).status).isEqualTo(404);
        assertThat(call("GET", secondPath + "/messages", firstGuest, null).status).isEqualTo(404);
        assertThat(call("POST", secondPath + "/messages", firstGuest, message("x")).status).isEqualTo(404);
        assertThat(call("GET", secondPath, new String[]{"X-Chat-Token", "wrong"}, null).status).isEqualTo(404);

        assertThatThrownBy(() -> connect(new String[]{"X-Chat-Token", "wrong"})).isInstanceOf(Exception.class);

        // Only the hash is stored
        assertThat(jdbcTemplate.queryForList("SELECT guest_token_hash FROM chat_conversations", String.class))
                .hasSize(2).doesNotContain(first.at("/chatToken").asString());
    }

    @Test
    void everyCustomerMessageNotifiesChatStaffInRealtime() throws Exception {
        BlockingQueue<String> agentBell = subscribe("/user/queue/notifications", jwt(agent));
        BlockingQueue<String> adminBell = subscribe("/user/queue/notifications", jwt(superAdmin));
        BlockingQueue<String> branchBell = subscribe("/user/queue/notifications", jwt(branchStaff));

        StartedChat chat = start("10.0.0.1");
        ChatVisitor guest = new ChatVisitor(null, chat.chatToken());
        UUID id = chat.conversation().id();
        chatService.sendAsVisitor(id, guest, "still there?");
        chatService.sendAsVisitor(id, guest, "hello?");

        for (BlockingQueue<String> bell : List.of(agentBell, adminBell)) {
            for (String text : List.of("Hi", "still there?", "hello?")) {
                assertThat(next(bell)).contains("CHAT_MESSAGE", "New message from Anna", text, id.toString());
            }
        }

        // Staff replies do not ring the staff bell
        chatService.replyAsStaff(id, agent.getId(), "yes");
        assertThat(agentBell.poll(300, TimeUnit.MILLISECONDS)).isNull();
        assertThat(branchBell.poll(300, TimeUnit.MILLISECONDS)).isNull();

        assertThat(chatNotifications(agent)).hasSize(3);
        assertThat(chatNotifications(superAdmin)).hasSize(3);
        assertThat(chatNotifications(otherPlatformUser)).isEmpty();
        assertThat(chatNotifications(branchStaff)).isEmpty();
    }

    @Test
    void closedChatReopensOnNewMessage() throws Exception {
        JsonNode started = call("POST", CHATS, null, guestBody("Hi")).data();
        String id = started.at("/conversation/id").asString();
        String[] guest = {"X-Chat-Token", started.at("/chatToken").asString()};

        assertThat(call("PATCH", STAFF_CHATS + "/" + id + "/close", jwt(agent), null).data().at("/status").asString())
                .isEqualTo("CLOSED");
        assertThat(call("GET", CHATS + "/" + id, guest, null).data().at("/status").asString()).isEqualTo("CLOSED");

        call("POST", CHATS + "/" + id + "/messages", guest, message("One more thing"));
        assertThat(call("GET", CHATS + "/" + id, guest, null).data().at("/status").asString()).isEqualTo("OPEN");
    }

    @Test
    void guestCanChatWithoutNameOrEmail() throws Exception {
        for (String body : List.of(message("anonymous"),
                "{\"name\":\" \",\"email\":\"\",\"phone\":\"\",\"message\":\"empty form fields\"}")) {
            JsonNode started = call("POST", CHATS, null, body).data();
            String id = started.at("/conversation/id").asString();
            String[] guest = {"X-Chat-Token", started.at("/chatToken").asString()};

            JsonNode chat = call("GET", STAFF_CHATS + "/" + id, jwt(agent), null).data();
            assertThat(chat.at("/name").asString()).isEqualTo("Guest");
            assertThat(chat.at("/email").isNull()).isTrue();
            assertThat(chat.at("/phone").isNull()).isTrue();
            assertThat(chat.at("/ipAddress").asString()).isNotBlank();

            BlockingQueue<String> inbox = subscribe(guest);
            assertThat(call("POST", STAFF_CHATS + "/" + id + "/messages", jwt(agent), message("Hello")).status)
                    .isEqualTo(201);
            assertThat(next(inbox)).contains("Hello");
        }
        assertThat(call("GET", STAFF_CHATS + "?search=guest", jwt(agent), null).data()).hasSize(2);
    }

    @Test
    void invalidInputIsRejected() throws Exception {
        assertThat(call("POST", CHATS, null,
                "{\"name\":\"A\",\"email\":\"not-an-email\",\"message\":\"x\"}").status).isEqualTo(400);
        assertThat(call("POST", CHATS, null, guestBody(" ")).status).isEqualTo(400);
        assertThat(call("POST", CHATS, null, guestBody("x".repeat(2001))).status).isEqualTo(400);
    }

    @Test
    void spamIsLimited() throws Exception {
        for (int i = 0; i < ChatService.MAX_NEW_CHATS_PER_IP_PER_HOUR; i++) {
            assertThat(call("POST", CHATS, null, guestBody("spam")).status).isEqualTo(201);
        }
        Reply blocked = call("POST", CHATS, null, guestBody("spam"));
        assertThat(blocked.status).isEqualTo(429);
        assertThat(blocked.body).contains("TOO_MANY_REQUESTS", "Too many chats started");

        StartedChat chat = start("10.0.0.2"); // another address is not affected
        ChatVisitor guest = new ChatVisitor(null, chat.chatToken());
        for (int i = 1; i < ChatService.MAX_VISITOR_MESSAGES_PER_MINUTE; i++) {
            chatService.sendAsVisitor(chat.conversation().id(), guest, "spam");
        }
        assertThatThrownBy(() -> chatService.sendAsVisitor(chat.conversation().id(), guest, "spam"))
                .isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void corsAllowsTheChatToken() throws Exception {
        HttpResponse<String> preflight = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(uri(CHATS))
                        .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "x-chat-token")
                        .header("Origin", "http://localhost:3000").build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(preflight.statusCode()).isEqualTo(200);
    }

    @Test
    void superAdminCanGiveChatPermissionToARole() throws Exception {
        RoleDao support = roleRepository.save(RoleDao.builder()
                .name("SUPPORT " + UUID.randomUUID()).scope(RoleScope.PLATFORM).build());
        UserDao supporter = user();
        userPlatformRoleRepository.save(UserPlatformRoleDao.builder().user(supporter).role(support).build());
        assertThat(call("GET", STAFF_CHATS, jwt(supporter), null).status).isEqualTo(403);

        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(
                        "http://localhost:" + port + "/api/v1/system/roles/" + support.getId() + "/permissions"))
                .header("Content-Type", "application/json")
                .header("Authorization", jwt(superAdmin)[1])
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"permissionCodes\":[\"CHAT_READ\",\"CHAT_REPLY\"]}"));
        HttpResponse<String> response =
                HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isBetween(200, 201);

        assertThat(call("GET", STAFF_CHATS, jwt(supporter), null).status).isEqualTo(200);
    }

    @Test
    void existingSuperAdminRoleGetsChatPermissionsOnUpgrade() {
        String schema = "upgrade_test";
        flyway(schema, "13").migrate();
        jdbcTemplate.update("INSERT INTO " + schema + ".roles (id, is_active, is_system, name, created_at, scope, updated_at) "
                + "VALUES (gen_random_uuid(), true, true, 'SYS_SUPER_ADMIN', now(), 'PLATFORM', now()), "
                + "(gen_random_uuid(), true, true, 'BRANCH_ADMIN', now(), 'BRANCH', now())");
        flyway(schema, "14").migrate();

        assertThat(jdbcTemplate.queryForList("SELECT r.name || ':' || p.name FROM " + schema + ".role_permissions rp "
                + "JOIN " + schema + ".roles r ON r.id = rp.role_id "
                + "JOIN " + schema + ".permissions p ON p.id = rp.permission_id", String.class))
                .containsExactlyInAnyOrder("SYS_SUPER_ADMIN:CHAT_READ", "SYS_SUPER_ADMIN:CHAT_REPLY");
    }

    // -----------------------------------------------------------------
    // helpers
    // -----------------------------------------------------------------

    private record Reply(int status, String body, JsonNode json) {
        JsonNode data() {
            return json.at("/data");
        }
    }

    private Flyway flyway(String schema, String target) {
        return Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration").schemas(schema).target(target).load();
    }

    private StartedChat start(String ip) {
        return chatService.startChat(null, StartChat.builder()
                .name("Anna").email("anna@example.test")
                .message("Hi").ipAddress(ip).build());
    }

    private List<String> chatNotifications(UserDao user) {
        return notificationService.getNotifications(
                        user.getId(), new FindAllNotificationsFilter(), PageRequest.of(0, 100))
                .filter(n -> n.type() == NotificationType.CHAT_MESSAGE)
                .map(Notification::title).toList();
    }

    private String guestBody(String message) {
        return "{\"name\":\"Anna Guest\",\"email\":\"anna@example.test\",\"phone\":\"+49123\",\"message\":\"" + message + "\"}";
    }

    private String message(String text) {
        return "{\"message\":\"" + text + "\"}";
    }

    private String[] jwt(UserDao user) {
        return new String[]{"Authorization", "Bearer " + jwtUtil.generateUserToken(user.getId(), user.getEmail())};
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + "/api/v1/chat" + path);
    }

    private Reply call(String method, String path, String[] auth, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .header("User-Agent", "TestBrowser/1.0")
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        if (auth != null) {
            request.header(auth[0], auth[1]);
        }
        HttpResponse<String> response =
                HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
        return new Reply(response.statusCode(), response.body(), json.readTree(response.body()));
    }

    private StompSession connect(String[] auth) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new StringMessageConverter() {
            @Override
            protected boolean supportsMimeType(MessageHeaders headers) {
                return true; // hand over the raw JSON
            }
        });
        StompHeaders headers = new StompHeaders();
        headers.add(auth[0], auth[1]);
        StompSession session = client.connectAsync(URI.create("ws://localhost:" + port + "/ws"),
                new WebSocketHttpHeaders(), headers, new StompSessionHandlerAdapter() {
                }).get(5, TimeUnit.SECONDS);
        sessions.add(session);
        return session;
    }

    private BlockingQueue<String> subscribe(String[] auth) throws Exception {
        return subscribe("/user/queue/chat", auth);
    }

    private BlockingQueue<String> subscribe(String destination, String[] auth) throws Exception {
        BlockingQueue<String> inbox = new LinkedBlockingQueue<>();
        connect(auth).subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return String.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                inbox.add((String) payload);
            }
        });
        Thread.sleep(500); // the broker sends no confirmation for a subscription
        return inbox;
    }

    private String next(BlockingQueue<String> inbox) throws InterruptedException {
        return inbox.poll(5, TimeUnit.SECONDS);
    }

    private BranchDao branch() {
        String suffix = UUID.randomUUID().toString();
        return branchRepository.save(BranchDao.builder().name("Branch " + suffix).code(suffix).build());
    }

    private UserDao user() {
        return userRepository.save(UserDao.builder()
                .firstName("Test").lastName("User").email(UUID.randomUUID() + "@example.test")
                .password("x").salt("x").build());
    }

    private Set<PermissionDao> permissions(List<String> codes) {
        return new HashSet<>(permissionRepository.findAllByNameIn(codes));
    }

    private UserDao platformUser(String... codes) {
        UserDao user = user();
        RoleDao role = roleRepository.save(RoleDao.builder()
                .name("PLATFORM " + UUID.randomUUID()).scope(RoleScope.PLATFORM)
                .permissions(permissions(List.of(codes))).build());
        userPlatformRoleRepository.save(UserPlatformRoleDao.builder().user(user).role(role).build());
        return user;
    }

    private UserDao branchUser(BranchDao branch, String... codes) {
        UserDao user = user();
        RoleDao role = roleRepository.save(RoleDao.builder()
                .name("STAFF").scope(RoleScope.BRANCH).branch(branch)
                .permissions(permissions(List.of(codes))).build());
        // Branch roles need a membership (V41), as the real provisioning creates it.
        userBranchRepository.save(UserBranchDao.builder().user(user).branch(branch).build());
        userBranchRoleRepository.save(UserBranchRoleDao.builder().user(user).branch(branch).role(role).build());
        return user;
    }
}
