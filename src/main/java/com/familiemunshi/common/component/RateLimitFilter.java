package com.familiemunshi.common.component;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static com.familiemunshi.common.utils.Constants.API_BASE;

/**
 * Throttles the endpoints anyone can call without signing in (sign-in,
 * checkout, job applications, chat, coupon checks, page views) per client IP
 * in fixed one-minute windows. Answers 429 with a Retry-After header.
 *
 * In memory, so the limit is per app instance; put a shared limiter (e.g. at
 * the proxy) in front when running several instances.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {

    /** method, path pattern (below API_BASE), requests per minute. */
    public record Rule(String method, String pattern, int perMinute) {
    }

    static final List<Rule> RULES = List.of(
            new Rule("POST", "/auth/login", 10),
            new Rule("POST", "/auth/signup", 5),
            new Rule("POST", "/auth/google", 10),
            new Rule("POST", "/auth/refresh-token", 30),
            new Rule("POST", "/auth/activate-branch-admin", 5),
            new Rule("POST", "/public/careers/*/apply", 3),
            new Rule("POST", "/public/shop-orders", 5),
            new Rule("POST", "/public/shop-orders/lookup", 20),
            new Rule("POST", "/public/shop-orders/*/cancel", 10),
            new Rule("POST", "/public/teamwear-orders", 5),
            new Rule("POST", "/public/teamwear-orders/lookup", 20),
            new Rule("POST", "/public/teamwear-orders/*/cancel", 10),
            new Rule("POST", "/public/coupons/validate", 20),
            new Rule("POST", "/public/published-styles/*/views", 60),
            new Rule("POST", "/chat/conversations", 5),
            new Rule("POST", "/chat/conversations/*/messages", 30));

    private static final long WINDOW_MS = 60_000;
    private static final AntPathMatcher PATHS = new AntPathMatcher();

    private record Window(long start, AtomicInteger count) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final boolean enabled;
    private final boolean trustForwardedFor;
    private final Clock clock;
    private volatile long lastSweep;

    @Autowired
    public RateLimitFilter(@Value("${rate-limit.enabled:true}") boolean enabled,
                           @Value("${rate-limit.trust-forwarded-for:false}") boolean trustForwardedFor) {
        this(enabled, trustForwardedFor, Clock.systemUTC());
    }

    RateLimitFilter(boolean enabled, boolean trustForwardedFor, Clock clock) {
        this.enabled = enabled;
        this.trustForwardedFor = trustForwardedFor;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enabled || rule(request) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Rule rule = rule(request);
        long now = clock.millis();
        sweep(now);
        String key = rule.pattern() + "|" + clientIp(request);
        Window w = windows.compute(key, (k, old) ->
                old == null || now - old.start() >= WINDOW_MS ? new Window(now, new AtomicInteger()) : old);
        if (w.count().incrementAndGet() > rule.perMinute()) {
            long retry = Math.max(1, (w.start() + WINDOW_MS - now + 999) / 1000);
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(retry));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"success\":false,\"status\":429,\"code\":\"TOO_MANY_REQUESTS\","
                    + "\"message\":\"Too many requests. Please try again in " + retry + " seconds.\",\"errors\":[]}");
            return;
        }
        chain.doFilter(request, response);
    }

    private Rule rule(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!path.startsWith(API_BASE)) return null;
        String rest = path.substring(API_BASE.length());
        for (Rule r : RULES) {
            if (r.method().equalsIgnoreCase(request.getMethod()) && PATHS.match(r.pattern(), rest)) return r;
        }
        return null;
    }

    private String clientIp(HttpServletRequest request) {
        if (trustForwardedFor) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    /** Drops finished windows now and then, so the map stays small. */
    private void sweep(long now) {
        if (now - lastSweep < WINDOW_MS) return;
        lastSweep = now;
        windows.entrySet().removeIf(e -> now - e.getValue().start() >= WINDOW_MS);
    }
}
