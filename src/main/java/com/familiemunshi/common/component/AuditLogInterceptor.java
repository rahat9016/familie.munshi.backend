package com.familiemunshi.common.component;

import com.familiemunshi.service.AuditLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.API_BASE;

/**
 * After every signed-in write request (POST / PUT / PATCH / DELETE) below the
 * API base, writes who did it, the path and the status to the audit log.
 * Customer-only routes (own lists, addresses, orders) and sign-in are left out.
 */
@Component
@RequiredArgsConstructor
public class AuditLogInterceptor implements HandlerInterceptor {

    private static final Set<String> WRITES = Set.of("POST", "PUT", "PATCH", "DELETE");
    private static final Set<String> SKIPPED = Set.of("auth", "public", "me", "addresses", "notifications", "chat");

    private final AuditLogService audit;

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (!WRITES.contains(request.getMethod())) return;
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!path.startsWith(API_BASE + "/")) return;
        String rest = path.substring(API_BASE.length() + 1);
        String resource = rest.contains("/") ? rest.substring(0, rest.indexOf('/')) : rest;
        if (SKIPPED.contains(resource) || rest.startsWith("shop-orders/mine") || rest.startsWith("users/me")) return;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) return;
        UUID actor;
        try {
            actor = UUID.fromString(auth.getName());
        } catch (IllegalArgumentException e) {
            return;
        }
        audit.record(actor, request.getMethod(), path, resource, response.getStatus(), request.getRemoteAddr());
    }
}
