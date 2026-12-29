package com.familiemunshi.common.component;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import static com.familiemunshi.common.utils.Constants.API_BASE;
import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private final AtomicLong now = new AtomicLong(1_000_000);
    private final Clock clock = new Clock() {
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(now.get()); }
    };

    private int status(RateLimitFilter f, String method, String path, String ip) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest(method, API_BASE + path);
        req.setRemoteAddr(ip);
        MockHttpServletResponse res = new MockHttpServletResponse();
        f.doFilter(req, res, new MockFilterChain());
        return res.getStatus();
    }

    @Test
    void limitsPerIpAndRouteThenResetsAfterAMinute() throws Exception {
        RateLimitFilter f = new RateLimitFilter(true, false, clock);
        for (int i = 0; i < 3; i++) assertThat(status(f, "POST", "/public/careers/abc/apply", "1.1.1.1")).isEqualTo(200);
        assertThat(status(f, "POST", "/public/careers/abc/apply", "1.1.1.1")).isEqualTo(429);
        // Other client and other route are not affected; reads are never limited.
        assertThat(status(f, "POST", "/public/careers/abc/apply", "2.2.2.2")).isEqualTo(200);
        assertThat(status(f, "GET", "/public/careers/abc", "1.1.1.1")).isEqualTo(200);
        assertThat(status(f, "POST", "/public/shop-orders", "1.1.1.1")).isEqualTo(200);

        now.addAndGet(60_000);
        assertThat(status(f, "POST", "/public/careers/abc/apply", "1.1.1.1")).isEqualTo(200);
    }

    @Test
    void disabledLetsEverythingThrough() throws Exception {
        RateLimitFilter f = new RateLimitFilter(false, false, clock);
        for (int i = 0; i < 20; i++) assertThat(status(f, "POST", "/auth/login", "1.1.1.1")).isEqualTo(200);
    }
}
