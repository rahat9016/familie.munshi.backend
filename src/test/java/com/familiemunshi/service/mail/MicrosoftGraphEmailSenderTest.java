package com.familiemunshi.service.mail;

import com.familiemunshi.common.configs.MailProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Graph sender against a local stub of the Entra token and Graph sendMail endpoints. */
class MicrosoftGraphEmailSenderTest {

    private final ObjectMapper json = JsonMapper.builder().build();
    private HttpServer server;
    private final AtomicInteger tokenCalls = new AtomicInteger();
    private final List<String> mailBodies = new CopyOnWriteArrayList<>();
    private final List<String> authHeaders = new CopyOnWriteArrayList<>();
    private final List<String> mailPaths = new CopyOnWriteArrayList<>();
    private volatile int[] mailStatuses = {202};
    private final AtomicInteger mailCalls = new AtomicInteger();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/tenant-1/oauth2/v2.0/token", ex -> {
            String form = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            int n = tokenCalls.incrementAndGet();
            boolean ok = form.contains("grant_type=client_credentials") && form.contains("client_id=app-1")
                    && form.contains("client_secret=s3cret") && form.contains("scope=");
            byte[] out = (ok ? "{\"access_token\":\"tok-" + n + "\",\"expires_in\":3600}"
                    : "{\"error\":\"invalid_client\"}").getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(ok ? 200 : 401, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        server.createContext("/v1.0/users/", ex -> {
            mailPaths.add(ex.getRequestURI().getRawPath());
            authHeaders.add(ex.getRequestHeaders().getFirst("Authorization"));
            mailBodies.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            int i = Math.min(mailCalls.getAndIncrement(), mailStatuses.length - 1);
            int status = mailStatuses[i];
            byte[] out = status == 202 ? new byte[0]
                    : "{\"error\":{\"code\":\"ErrorX\",\"message\":\"secret detail\"}}".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(status, status == 202 ? -1 : out.length);
            if (out.length > 0) ex.getResponseBody().write(out);
            ex.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private MicrosoftGraphEmailSender sender() {
        MailProperties p = new MailProperties();
        p.setProvider("microsoft");
        p.setFrom("noreply@familiemunshi.de");
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        p.getMicrosoft().setTenantId("tenant-1");
        p.getMicrosoft().setClientId("app-1");
        p.getMicrosoft().setClientSecret("s3cret");
        p.getMicrosoft().setAuthorityUrl(base);
        p.getMicrosoft().setGraphUrl(base);
        return new MicrosoftGraphEmailSender(p, json);
    }

    @Test
    void sendsHtmlMailAsSenderMailbox() {
        sender().send(new EmailMessage(List.of("a@example.com", "b@example.com"), "Hallo", "<b>Hi</b>", "help@example.com"));

        assertThat(mailPaths).containsExactly("/v1.0/users/noreply%40familiemunshi.de/sendMail");
        assertThat(authHeaders).containsExactly("Bearer tok-1");
        Map<?, ?> body = json.readValue(mailBodies.getFirst(), Map.class);
        assertThat(body.get("saveToSentItems")).isEqualTo(false);
        Map<?, ?> msg = (Map<?, ?>) body.get("message");
        assertThat(msg.get("subject")).isEqualTo("Hallo");
        assertThat(msg.get("body")).isEqualTo(Map.of("contentType", "HTML", "content", "<b>Hi</b>"));
        assertThat(msg.get("toRecipients")).isEqualTo(List.of(
                Map.of("emailAddress", Map.of("address", "a@example.com")),
                Map.of("emailAddress", Map.of("address", "b@example.com"))));
        assertThat(msg.get("replyTo")).isEqualTo(List.of(Map.of("emailAddress", Map.of("address", "help@example.com"))));
    }

    @Test
    void cachesTokenAcrossSends() {
        MicrosoftGraphEmailSender s = sender();
        s.send(EmailMessage.of("a@example.com", "One", "x"));
        s.send(EmailMessage.of("a@example.com", "Two", "x"));
        assertThat(tokenCalls.get()).isEqualTo(1);
        assertThat(authHeaders).containsExactly("Bearer tok-1", "Bearer tok-1");
    }

    @Test
    void refreshesTokenOnceOn401() {
        mailStatuses = new int[]{401, 202};
        sender().send(EmailMessage.of("a@example.com", "Hi", "x"));
        assertThat(tokenCalls.get()).isEqualTo(2);
        assertThat(authHeaders).containsExactly("Bearer tok-1", "Bearer tok-2");
    }

    @Test
    void throttlingIsRetryableAndHidesResponseDetail() {
        mailStatuses = new int[]{429};
        assertThatThrownBy(() -> sender().send(EmailMessage.of("a@example.com", "Hi", "x")))
                .isInstanceOfSatisfying(EmailDeliveryException.class, e -> {
                    assertThat(e.isRetryable()).isTrue();
                    assertThat(e.getMessage()).contains("429").contains("ErrorX").doesNotContain("secret detail");
                });
    }

    @Test
    void forbiddenIsNotRetryable() {
        mailStatuses = new int[]{403};
        assertThatThrownBy(() -> sender().send(EmailMessage.of("a@example.com", "Hi", "x")))
                .isInstanceOfSatisfying(EmailDeliveryException.class, e -> assertThat(e.isRetryable()).isFalse());
    }

    @Test
    void refusesToStartWithoutConfig() {
        MailProperties p = new MailProperties();
        p.setProvider("microsoft");
        assertThatThrownBy(() -> new MicrosoftGraphEmailSender(p, json))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MS_GRAPH_CLIENT_SECRET");
    }
}
