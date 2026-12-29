package com.familiemunshi.service;

import com.familiemunshi.common.policy.PermissionPolicy;
import com.familiemunshi.common.service.FileStorageService;
import com.familiemunshi.common.service.TokenRevocationService;
import com.familiemunshi.common.utils.JwtUtil;
import com.familiemunshi.jpa.daos.*;
import com.familiemunshi.jpa.repositories.*;
import com.familiemunshi.service.entities.Branch;
import com.familiemunshi.service.entities.Notification;
import com.familiemunshi.service.entities.User;
import com.familiemunshi.service.enums.NotificationCategory;
import com.familiemunshi.service.enums.NotificationType;
import com.familiemunshi.service.enums.RoleScope;
import com.familiemunshi.service.exceptions.NotificationNotFoundException;
import com.familiemunshi.service.filters.FindAllNotificationsFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.converter.StringMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real websocket clients and a real PostgreSQL: who receives which notification. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "jwt.secret=dGVzdC1vbmx5LXNlY3JldC1rZXktMzItYnl0ZXMtbG9uZyEh",
        "branch-admin.email-domain=example.test",
        "branch-admin.common-password=test-password-123",
        "storage.type=none",
        "spring.flyway.baseline-on-migrate=false",
        "websocket.token-check-interval-ms=200"
})
@Testcontainers
class NotificationRealtimeTest {

    private static final String QUEUE = "/user/queue/notifications";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:16-alpine");

    @MockitoBean
    private FileStorageService fileStorageService;

    @LocalServerPort
    private int port;

    @Autowired private NotificationService notificationService;
    @Autowired private BranchService branchService;
    @Autowired private UserService userService;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private TokenRevocationService tokenRevocationService;
    @Autowired private SimpUserRegistry simpUserRegistry;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PermissionRepository permissionRepository;
    @Autowired private UserBranchRoleRepository userBranchRoleRepository;
    @Autowired private UserBranchRepository userBranchRepository;
    @Autowired private UserPlatformRoleRepository userPlatformRoleRepository;

    private final List<WebSocketStompClient> clients = new ArrayList<>();

    private BranchDao branchA;
    private BranchDao branchB;
    private UserDao staffA;
    private UserDao staffB;
    private UserDao staffAWithoutOrderAccess;
    private UserDao superAdmin;

    @BeforeEach
    void setUp() {
        branchA = branch();
        branchB = branch();
        staffA = branchUser(branchA, "ORDER_READ", "ORDER_UPDATE");
        staffB = branchUser(branchB, "ORDER_READ", "ORDER_UPDATE");
        staffAWithoutOrderAccess = branchUser(branchA, "PRODUCT_READ");

        RoleDao superAdminRole = roleRepository
                .findByNameIgnoreCaseAndScope("SYS_SUPER_ADMIN", RoleScope.PLATFORM)
                .orElseGet(() -> roleRepository.save(RoleDao.builder()
                        .name("SYS_SUPER_ADMIN").scope(RoleScope.PLATFORM).isSystem(true)
                        .permissions(new HashSet<>(permissionRepository.findAllByNameIn(
                                PermissionPolicy.getPlatformPermissions())))
                        .build()));
        superAdmin = user();
        userPlatformRoleRepository.save(
                UserPlatformRoleDao.builder().user(superAdmin).role(superAdminRole).build());
    }

    @AfterEach
    void tearDown() {
        clients.forEach(WebSocketStompClient::stop);
    }

    @Test
    void orderReachesOnlyItsOwnBranchAndSuperAdmin() throws Exception {
        BlockingQueue<String> inboxA = subscribe(staffA);
        BlockingQueue<String> inboxB = subscribe(staffB);
        BlockingQueue<String> inboxNoAccess = subscribe(staffAWithoutOrderAccess);
        BlockingQueue<String> inboxSuperAdmin = subscribe(superAdmin);

        Notification order = placeOrder(branchA);

        assertThat(inboxA.poll(5, TimeUnit.SECONDS))
                .contains(order.id().toString(), "ORDER_PLACED", branchA.getId().toString(), branchA.getName());
        assertThat(inboxSuperAdmin.poll(5, TimeUnit.SECONDS)).contains(order.id().toString());
        assertThat(inboxB.poll(500, TimeUnit.MILLISECONDS)).isNull();
        assertThat(inboxNoAccess.poll(500, TimeUnit.MILLISECONDS)).isNull();

        // Same rule over the stored history
        assertThat(visibleIds(staffA)).containsExactly(order.id());
        assertThat(visibleIds(superAdmin)).contains(order.id());
        assertThat(visibleIds(staffB)).isEmpty();
        assertThat(visibleIds(staffAWithoutOrderAccess)).isEmpty();
    }

    @Test
    void superAdminReceivesEveryBranchAndCanFilter() throws Exception {
        BlockingQueue<String> inbox = subscribe(superAdmin);

        Notification orderA = placeOrder(branchA);
        Notification orderB = placeOrder(branchB);

        assertThat(inbox.poll(5, TimeUnit.SECONDS)).contains(orderA.id().toString());
        assertThat(inbox.poll(5, TimeUnit.SECONDS)).contains(orderB.id().toString());

        FindAllNotificationsFilter filter = new FindAllNotificationsFilter();
        filter.setBranchId(branchB.getId());
        filter.setCategory(NotificationCategory.ORDER);
        assertThat(ids(superAdmin, filter)).containsExactly(orderB.id());

        // Asking for a foreign branch does not widen a branch user's access
        assertThat(ids(staffA, filter)).isEmpty();
    }

    @Test
    void branchMessageReachesWholeBranchAndDirectMessageOnlyRecipientAndSuperAdmin() {
        Notification toBranch = notificationService.notifyBranch(
                NotificationType.MESSAGE_RECEIVED, branchA.getId(), "Message", "Hello branch", null);
        Notification toUser = notificationService.notifyUser(
                NotificationType.MESSAGE_RECEIVED, staffA.getId(), "Message", "Hello you", null);

        assertThat(visibleIds(staffA)).containsExactlyInAnyOrder(toBranch.id(), toUser.id());
        assertThat(visibleIds(staffAWithoutOrderAccess)).containsExactly(toBranch.id());
        assertThat(visibleIds(staffB)).isEmpty();
        assertThat(visibleIds(superAdmin)).contains(toBranch.id(), toUser.id());
    }

    @Test
    void messagesArriveInRealtime() throws Exception {
        BlockingQueue<String> inboxA = subscribe(staffA);
        BlockingQueue<String> inboxColleague = subscribe(staffAWithoutOrderAccess);
        BlockingQueue<String> inboxB = subscribe(staffB);
        BlockingQueue<String> inboxSuperAdmin = subscribe(superAdmin);

        notificationService.notifyBranch(
                NotificationType.MESSAGE_RECEIVED, branchA.getId(), "Message", "Hello branch", null);
        for (BlockingQueue<String> inbox : List.of(inboxA, inboxColleague, inboxSuperAdmin)) {
            assertThat(inbox.poll(5, TimeUnit.SECONDS)).contains("MESSAGE_RECEIVED", "Hello branch");
        }

        notificationService.notifyUser(
                NotificationType.MESSAGE_RECEIVED, staffA.getId(), "Message", "Hello you", null);
        for (BlockingQueue<String> inbox : List.of(inboxA, inboxSuperAdmin)) {
            assertThat(inbox.poll(5, TimeUnit.SECONDS)).contains("MESSAGE_RECEIVED", "Hello you");
        }

        assertThat(inboxColleague.poll(500, TimeUnit.MILLISECONDS)).isNull();
        assertThat(inboxB.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void ordersCannotBeSentWithoutABranch() {
        assertThatThrownBy(() -> notificationService.notifySuperAdmins(
                NotificationType.ORDER_PLACED, "Order", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> notificationService.notifyUser(
                NotificationType.ORDER_PLACED, staffA.getId(), "Order", null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rolledBackOrderSendsNothing() throws Exception {
        BlockingQueue<String> inbox = subscribe(staffA);

        transactionTemplate.executeWithoutResult(status -> {
            placeOrder(branchA);
            status.setRollbackOnly();
        });

        assertThat(inbox.poll(500, TimeUnit.MILLISECONDS)).isNull();
        assertThat(visibleIds(staffA)).isEmpty();
    }

    @Test
    void losingTheBranchRoleHidesItsNotifications() {
        placeOrder(branchA);
        assertThat(visibleIds(staffA)).hasSize(1);

        userBranchRoleRepository.deleteAll(userBranchRoleRepository.findAll().stream()
                .filter(assignment -> assignment.getUser().getId().equals(staffA.getId()))
                .toList());

        assertThat(visibleIds(staffA)).isEmpty();
        assertThat(notificationService.countUnread(staffA.getId())).isZero();
    }

    @Test
    void creatingBranchesAndUsersNotifies() {
        UUID newBranchId = branchService.createBranch(
                Branch.builder().name("New " + UUID.randomUUID()).isActive(true).build(), null).branch().id();

        UserDao managerA = branchUser(branchA, "USER_READ");
        RoleDao roleA = roleRepository.save(RoleDao.builder()
                .name("CASHIER").scope(RoleScope.BRANCH).branch(branchA).build());
        UUID newUserId = userService.createUserWithRole(
                superAdmin.getId(),
                User.builder().firstName("New").lastName("Cashier").email(UUID.randomUUID() + "@example.test")
                        .password("Password123!").isActive(true).build(),
                roleA.getId(), branchA.getId(), null).id();

        assertThat(references(superAdmin)).contains(newBranchId, newUserId);
        assertThat(references(managerA)).containsExactly(newUserId);
        assertThat(references(staffB)).isEmpty();
    }

    @Test
    void readStateIsPerUser() {
        Notification first = placeOrder(branchA);
        placeOrder(branchA);
        placeOrder(branchB);
        long superAdminUnread = notificationService.countUnread(superAdmin.getId());
        assertThat(notificationService.countUnread(staffA.getId())).isEqualTo(2);

        notificationService.markRead(staffA.getId(), first.id());
        notificationService.markRead(staffA.getId(), first.id());
        assertThat(notificationService.countUnread(staffA.getId())).isEqualTo(1);

        FindAllNotificationsFilter unread = new FindAllNotificationsFilter();
        unread.setUnreadOnly(true);
        assertThat(ids(staffA, unread)).hasSize(1).doesNotContain(first.id());

        notificationService.markAllRead(staffA.getId());
        assertThat(notificationService.countUnread(staffA.getId())).isZero();
        assertThat(notificationService.countUnread(staffB.getId())).isEqualTo(1);
        assertThat(notificationService.countUnread(superAdmin.getId())).isEqualTo(superAdminUnread);

        assertThatThrownBy(() -> notificationService.markRead(staffB.getId(), first.id()))
                .isInstanceOf(NotificationNotFoundException.class);
    }

    @Test
    void restApiRequiresLoginAndEnforcesBranch() throws Exception {
        Notification order = placeOrder(branchA);

        assertThat(http("GET", "", null).statusCode()).isEqualTo(401);

        HttpResponse<String> list = http("GET", "?category=ORDER&unreadOnly=true", staffA);
        assertThat(list.statusCode()).isEqualTo(200);
        assertThat(list.body()).contains(order.id().toString(), "\"read\":false");

        assertThat(http("GET", "/unread-count", staffA).body()).contains("\"unreadCount\":1");
        assertThat(http("PATCH", "/" + order.id() + "/read", staffB).statusCode()).isEqualTo(404);
        assertThat(http("PATCH", "/" + order.id() + "/read", staffA).statusCode()).isEqualTo(200);
        assertThat(http("GET", "", staffA).body()).contains("\"read\":true");
        assertThat(http("PATCH", "/read-all", staffA).statusCode()).isEqualTo(200);
    }

    @Test
    void socketRejectsMissingTokenAndForeignDestinations() throws Exception {
        assertThatThrownBy(() -> connect(null)).isInstanceOf(Exception.class);
        assertThatThrownBy(() -> connect("not-a-token")).isInstanceOf(Exception.class);

        for (String destination : List.of("/queue/notifications", "/queue/**", "/user/" + staffB.getId() + "/queue/notifications")) {
            StompSession session = connect(token(staffA));
            session.subscribe(destination, frames(new LinkedBlockingQueue<>()));
            await(() -> !session.isConnected());
        }
    }

    @Test
    void logoutClosesTheSocket() throws Exception {
        String token = token(staffA);
        StompSession session = connect(token);
        Thread.sleep(500);
        assertThat(session.isConnected()).isTrue();

        tokenRevocationService.revoke(token, 60_000);

        await(() -> !session.isConnected());
    }

    // -----------------------------------------------------------------
    // helpers
    // -----------------------------------------------------------------

    /** Stands in for the future order service. */
    private Notification placeOrder(BranchDao branch) {
        return notificationService.notifyBranch(
                NotificationType.ORDER_PLACED, branch.getId(), "New order", "Order #1", UUID.randomUUID());
    }

    private List<UUID> visibleIds(UserDao user) {
        return ids(user, new FindAllNotificationsFilter());
    }

    private List<UUID> ids(UserDao user, FindAllNotificationsFilter filter) {
        return notificationService.getNotifications(user.getId(), filter, PageRequest.of(0, 100))
                .map(Notification::id)
                .getContent();
    }

    private List<UUID> references(UserDao user) {
        return notificationService
                .getNotifications(user.getId(), new FindAllNotificationsFilter(), PageRequest.of(0, 100))
                .map(Notification::referenceId)
                .getContent();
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

    private UserDao branchUser(BranchDao branch, String... permissions) {
        UserDao user = user();
        RoleDao role = roleRepository.save(RoleDao.builder()
                .name("STAFF " + UUID.randomUUID()).scope(RoleScope.BRANCH).branch(branch)
                .permissions(new HashSet<>(permissionRepository.findAllByNameIn(List.of(permissions))))
                .build());
        // Branch roles need a membership (V41), as the real provisioning creates it.
        userBranchRepository.save(UserBranchDao.builder().user(user).branch(branch).build());
        userBranchRoleRepository.save(
                UserBranchRoleDao.builder().user(user).branch(branch).role(role).build());
        return user;
    }

    private String token(UserDao user) {
        return jwtUtil.generateUserToken(user.getId(), user.getEmail());
    }

    private StompSession connect(String token) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new StringMessageConverter() {
            @Override
            protected boolean supportsMimeType(org.springframework.messaging.MessageHeaders headers) {
                return true; // hand over the raw JSON
            }
        });
        clients.add(client);

        StompHeaders headers = new StompHeaders();
        if (token != null) {
            headers.add("Authorization", "Bearer " + token);
        }
        return client.connectAsync(
                URI.create("ws://localhost:" + port + "/ws"),
                new WebSocketHttpHeaders(),
                headers,
                new StompSessionHandlerAdapter() {
                }
        ).get(5, TimeUnit.SECONDS);
    }

    private BlockingQueue<String> subscribe(UserDao user) throws Exception {
        BlockingQueue<String> inbox = new LinkedBlockingQueue<>();
        connect(token(user)).subscribe(QUEUE, frames(inbox));

        await(() -> {
            SimpUser connected = simpUserRegistry.getUser(user.getId().toString());
            return connected != null
                    && connected.getSessions().stream().anyMatch(s -> !s.getSubscriptions().isEmpty());
        });
        Thread.sleep(200); // the broker registers the subscription on another thread
        return inbox;
    }

    private StompFrameHandler frames(BlockingQueue<String> inbox) {
        return new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return String.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                inbox.add((String) payload);
            }
        };
    }

    private HttpResponse<String> http(String method, String path, UserDao user) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/api/v1/notifications" + path))
                .method(method, HttpRequest.BodyPublishers.noBody());
        if (user != null) {
            request.header("Authorization", "Bearer " + token(user));
        }
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5_000;
        while (!condition.getAsBoolean()) {
            assertThat(System.currentTimeMillis()).as("Timed out waiting").isLessThan(deadline);
            Thread.sleep(50);
        }
    }
}
