package com.familiemunshi.common.component;

import com.familiemunshi.service.exceptions.InvalidCredentialsException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.LocatorAdapter;
import io.jsonwebtoken.ProtectedHeader;
import io.jsonwebtoken.security.Jwk;
import io.jsonwebtoken.security.JwkSet;
import io.jsonwebtoken.security.Jwks;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.Key;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Verifies a Google Sign-In ID token (the "credential" from Google Identity
 * Services): RS256 signature against Google's published keys, issuer,
 * audience (our OAuth client id), expiry and a verified e-mail.
 */
@Slf4j
@Component
public class GoogleTokenVerifier {

    private static final URI CERTS = URI.create("https://www.googleapis.com/oauth2/v3/certs");
    private static final Set<String> ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");
    private static final Pattern MAX_AGE = Pattern.compile("max-age=(\\d+)");

    public record GoogleProfile(String email, String givenName, String familyName, String picture) {
    }

    private final String clientId;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final Map<String, Key> keys = new ConcurrentHashMap<>();
    private volatile Instant keysExpireAt = Instant.EPOCH;

    public GoogleTokenVerifier(@Value("${google.client-id:}") String clientId) {
        this.clientId = clientId == null ? "" : clientId.trim();
    }

    public GoogleProfile verify(String idToken) {
        if (clientId.isEmpty()) {
            log.warn("Google login attempted but google.client-id is not configured");
            throw new InvalidCredentialsException();
        }
        Claims claims;
        try {
            claims = Jwts.parser()
                    .keyLocator(new LocatorAdapter<Key>() {
                        @Override
                        protected Key locate(ProtectedHeader header) {
                            return key(header.getKeyId());
                        }
                    })
                    .requireAudience(clientId)
                    .clockSkewSeconds(60)
                    .build()
                    .parseSignedClaims(idToken)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidCredentialsException();
        }
        if (!ISSUERS.contains(claims.getIssuer())) throw new InvalidCredentialsException();
        Object verified = claims.get("email_verified");
        String email = claims.get("email", String.class);
        if (email == null || email.isBlank() || !(Boolean.TRUE.equals(verified) || "true".equals(verified))) {
            throw new InvalidCredentialsException();
        }
        return new GoogleProfile(email, claims.get("given_name", String.class),
                claims.get("family_name", String.class), claims.get("picture", String.class));
    }

    private Key key(String kid) {
        if (kid == null) throw new InvalidCredentialsException();
        if (Instant.now().isAfter(keysExpireAt) || !keys.containsKey(kid)) refreshKeys();
        Key key = keys.get(kid);
        if (key == null) throw new InvalidCredentialsException();
        return key;
    }

    private synchronized void refreshKeys() {
        try {
            HttpResponse<String> res = http.send(HttpRequest.newBuilder(CERTS).timeout(Duration.ofSeconds(5)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) throw new IllegalStateException("HTTP " + res.statusCode());
            JwkSet set = Jwks.setParser().build().parse(res.body());
            keys.clear();
            for (Jwk<?> jwk : set) keys.put(jwk.getId(), jwk.toKey());
            long maxAge = res.headers().firstValue("cache-control")
                    .map(MAX_AGE::matcher).filter(Matcher::find).map(m -> Long.parseLong(m.group(1))).orElse(3600L);
            keysExpireAt = Instant.now().plusSeconds(Math.max(60, maxAge));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InvalidCredentialsException();
        } catch (Exception e) {
            log.warn("Could not load Google signing keys: {}", e.getMessage());
            throw new InvalidCredentialsException();
        }
    }
}
