package com.familiemunshi.common.component;

import com.familiemunshi.common.service.TokenRevocationService;
import com.familiemunshi.common.utils.JwtUtil;
import com.familiemunshi.jpa.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.NOTIFICATION_QUEUE;

/**
 * /ws is public at the HTTP level (browsers cannot set headers on the
 * handshake), so every socket authenticates here with the same checks as
 * FilterApiRequest, using the Authorization header of the CONNECT frame.
 */
@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {

    private static final String ALLOWED_DESTINATION = "/user" + NOTIFICATION_QUEUE;

    private final JwtUtil jwtUtil;
    private final TokenRevocationService tokenRevocationService;
    private final UserRepository userRepository;
    private final WebSocketSessionRegistry sessionRegistry;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message; // heartbeat
        }

        switch (accessor.getCommand()) {
            case CONNECT, STOMP -> authenticate(accessor);
            case SUBSCRIBE -> {
                // Only the caller's own queue: raw broker destinations would expose other users.
                if (accessor.getUser() == null || !ALLOWED_DESTINATION.equals(accessor.getDestination())) {
                    throw new AccessDeniedException("Subscription not allowed");
                }
            }
            case SEND -> throw new AccessDeniedException("Sending is not allowed");
            default -> {
            }
        }
        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new BadCredentialsException("Access token required");
        }

        String token = header.substring(7);
        if (!jwtUtil.validateUserToken(token) || tokenRevocationService.isRevoked(token)) {
            throw new BadCredentialsException("Invalid or expired access token");
        }

        UUID userId = jwtUtil.extractUserId(token);
        if (!userRepository.existsByIdAndIsActiveTrue(userId)) {
            throw new BadCredentialsException("User not found or inactive");
        }

        accessor.setUser(new UsernamePasswordAuthenticationToken(userId.toString(), null, List.of()));
        sessionRegistry.authenticated(accessor.getSessionId(), token);
    }
}
