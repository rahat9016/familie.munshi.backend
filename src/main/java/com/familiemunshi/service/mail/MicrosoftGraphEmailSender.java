package com.familiemunshi.service.mail;

import com.familiemunshi.common.configs.MailProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sends through Microsoft Graph {@code POST /users/{from}/sendMail} with an
 * app-only token (OAuth2 client credentials). The access token is cached until
 * shortly before it expires. Secrets and tokens are never logged.
 *
 * <p>Entra ID setup: app registration → client secret → API permission
 * Microsoft Graph / Application / Mail.Send (admin consent), then restrict the
 * app to the sender mailbox with an Exchange RBAC for Applications scope.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "mail.provider", havingValue = "microsoft")
public class MicrosoftGraphEmailSender implements EmailSender {

    private static final Duration TIMEOUT = Duration.ofSeconds(15);
    private static final Duration TOKEN_SKEW = Duration.ofSeconds(60);

    private final MailProperties.Microsoft cfg;
    private final String from;
    private final ObjectMapper objectMapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private String token;
    private Instant tokenExpiresAt = Instant.EPOCH;

    public MicrosoftGraphEmailSender(MailProperties props, ObjectMapper objectMapper) {
        this.cfg = props.getMicrosoft();
        this.from = props.getFrom() == null ? "" : props.getFrom().trim();
        this.objectMapper = objectMapper;
        if (blank(cfg.getTenantId()) || blank(cfg.getClientId()) || blank(cfg.getClientSecret()) || !from.contains("@")) {
            throw new IllegalStateException("mail.provider=microsoft needs MAIL_FROM, MS_GRAPH_TENANT_ID, "
                    + "MS_GRAPH_CLIENT_ID and MS_GRAPH_CLIENT_SECRET");
        }
    }

    @Override
    public void send(EmailMessage message) {
        HttpResponse<String> res = post(message, accessToken());
        if (res.statusCode() == 401) {
            // Token revoked or rotated early: fetch a fresh one once.
            invalidateToken();
            res = post(message, accessToken());
        }
        int status = res.statusCode();
        if (status == 202) return;
        boolean retryable = status == 429 || status >= 500;
        throw new EmailDeliveryException("Graph sendMail failed with HTTP " + status + errorCode(res.body()), retryable);
    }

    private HttpResponse<String> post(EmailMessage m, String bearer) {
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("subject", m.subject());
        msg.put("body", Map.of("contentType", "HTML", "content", m.html()));
        msg.put("toRecipients", recipients(m.to()));
        if (!blank(m.replyTo())) msg.put("replyTo", recipients(List.of(m.replyTo())));
        String json = objectMapper.writeValueAsString(Map.of("message", msg, "saveToSentItems", cfg.isSaveToSentItems()));

        HttpRequest req = HttpRequest.newBuilder(URI.create(trimSlash(cfg.getGraphUrl()) + "/v1.0/users/"
                        + URLEncoder.encode(from, StandardCharsets.UTF_8) + "/sendMail"))
                .timeout(TIMEOUT)
                .header("Authorization", "Bearer " + bearer)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return exchange(req);
    }

    synchronized String accessToken() {
        if (token != null && Instant.now().isBefore(tokenExpiresAt)) return token;
        String form = "client_id=" + enc(cfg.getClientId())
                + "&client_secret=" + enc(cfg.getClientSecret())
                + "&scope=" + enc(trimSlash(cfg.getGraphUrl()) + "/.default")
                + "&grant_type=client_credentials";
        HttpRequest req = HttpRequest.newBuilder(URI.create(trimSlash(cfg.getAuthorityUrl()) + "/"
                        + enc(cfg.getTenantId()) + "/oauth2/v2.0/token"))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> res = exchange(req);
        if (res.statusCode() != 200) {
            boolean retryable = res.statusCode() == 429 || res.statusCode() >= 500;
            throw new EmailDeliveryException("Microsoft token request failed with HTTP " + res.statusCode()
                    + errorCode(res.body()), retryable);
        }
        Map<?, ?> body = objectMapper.readValue(res.body(), Map.class);
        Object value = body.get("access_token");
        if (!(value instanceof String t) || t.isBlank()) {
            throw new EmailDeliveryException("Microsoft token response has no access_token", false);
        }
        long expiresIn = body.get("expires_in") instanceof Number n ? n.longValue() : 3600;
        token = t;
        tokenExpiresAt = Instant.now().plusSeconds(expiresIn).minus(TOKEN_SKEW);
        return token;
    }

    private synchronized void invalidateToken() {
        token = null;
        tokenExpiresAt = Instant.EPOCH;
    }

    private HttpResponse<String> exchange(HttpRequest req) {
        try {
            return http.send(req, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new EmailDeliveryException("Microsoft Graph unreachable: " + e.getClass().getSimpleName(), true, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EmailDeliveryException("Interrupted while sending e-mail", false, e);
        }
    }

    /** Graph/Entra error code only (e.g. " (ErrorAccessDenied)"); never the full body. */
    private String errorCode(String body) {
        try {
            Map<?, ?> map = objectMapper.readValue(body, Map.class);
            Object err = map.get("error");
            Object code = err instanceof Map<?, ?> e ? e.get("code") : err;
            return code instanceof String s && !s.isBlank() ? " (" + s + ")" : "";
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static List<Map<String, Object>> recipients(List<String> addresses) {
        return addresses.stream()
                .map(a -> Map.<String, Object>of("emailAddress", Map.of("address", a.trim())))
                .toList();
    }

    private static String enc(String v) {
        return URLEncoder.encode(v == null ? "" : v.trim(), StandardCharsets.UTF_8);
    }

    private static String trimSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static boolean blank(String v) {
        return v == null || v.isBlank();
    }
}
