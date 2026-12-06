package com.paysplit.security;

import com.paysplit.config.PaySplitProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixed-window rate limiter per client IP and endpoint group.
 * In-memory is enough for one instance on a free host; with several instances this would move to Redis.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final PaySplitProperties props;
    private final Clock clock;

    public RateLimitFilter(PaySplitProperties props, Clock clock) {
        this.props = props;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String path = req.getRequestURI();
        Integer limit = null;
        String group = null;
        if (path.startsWith("/api/v1/auth/")) {
            limit = props.rateLimit().authPerMinute();
            group = "auth:" + path;
        } else if ("POST".equals(req.getMethod()) && (path.startsWith("/api/v1/kyc") || path.contains("/run-now")
                || path.contains("/withdraw") || path.startsWith("/api/v1/beneficiaries"))) {
            limit = props.rateLimit().sensitivePerMinute();
            group = "sensitive";
        }
        if (limit != null) {
            long minute = clock.millis() / 60_000;
            String key = group + "|" + ClientIp.of(req);
            Window w = windows.compute(key, (k, old) -> old == null || old.minute != minute ? new Window(minute) : old);
            if (w.count.incrementAndGet() > limit) {
                res.setStatus(429);
                res.setHeader("Retry-After", "60");
                res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                res.getWriter().write("{\"status\":429,\"code\":\"RATE_LIMITED\",\"message\":\"Too many requests. Try again in a minute.\"}");
                return;
            }
            if (windows.size() > 50_000) {
                windows.entrySet().removeIf(e -> e.getValue().minute != minute);
            }
        }
        chain.doFilter(req, res);
    }

    private static final class Window {
        final long minute;
        final java.util.concurrent.atomic.AtomicInteger count = new java.util.concurrent.atomic.AtomicInteger();

        Window(long minute) {
            this.minute = minute;
        }
    }
}
