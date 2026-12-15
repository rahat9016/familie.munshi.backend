package com.familiemunshi.common.component;

import com.familiemunshi.common.service.TokenRevocationService;
import com.familiemunshi.common.utils.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Closes sockets whose access token expired or was revoked by logout. Without
 * this, a socket opened with a 15 minute token would stay open indefinitely.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketSessionRegistry {

    private static final CloseStatus TOKEN_NO_LONGER_VALID =
            CloseStatus.POLICY_VIOLATION.withReason("Access token expired or revoked");

    private final JwtUtil jwtUtil;
    private final TokenRevocationService tokenRevocationService;

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, String> tokens = new ConcurrentHashMap<>();

    public void add(WebSocketSession session) {
        sessions.put(session.getId(), session);
    }

    public void authenticated(String sessionId, String token) {
        tokens.put(sessionId, token);
    }

    public void remove(String sessionId) {
        sessions.remove(sessionId);
        tokens.remove(sessionId);
    }

    @Scheduled(fixedDelayString = "${websocket.token-check-interval-ms:30000}")
    public void closeInvalidSessions() {
        tokens.forEach((sessionId, token) -> {
            if (jwtUtil.getRemainingMillis(token) > 0 && !tokenRevocationService.isRevoked(token)) {
                return;
            }

            WebSocketSession session = sessions.get(sessionId);
            remove(sessionId);
            if (session == null) {
                return;
            }
            try {
                session.close(TOKEN_NO_LONGER_VALID);
            } catch (IOException exception) {
                log.debug("Could not close websocket session {}", sessionId, exception);
            }
        });
    }
}
