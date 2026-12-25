package com.tradex.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lightweight zero-dependency sliding-window rate limiter.
 * Protects auth endpoints against brute-force abuse while allowing normal trading traffic.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final boolean enabled;
    private final int authLimitPerMinute;
    private final int orderLimitPerMinute;
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public RateLimitFilter(
            @Value("${tradex.security.rate-limit.enabled:true}") boolean enabled,
            @Value("${tradex.security.rate-limit.auth-per-minute:30}") int authLimitPerMinute,
            @Value("${tradex.security.rate-limit.orders-per-minute:120}") int orderLimitPerMinute) {
        this.enabled = enabled;
        this.authLimitPerMinute = authLimitPerMinute;
        this.orderLimitPerMinute = orderLimitPerMinute;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }
        String path = request.getRequestURI();
        int limit = 0;
        String bucket = null;
        if (path.startsWith("/api/v1/auth/login") || path.startsWith("/api/v1/auth/register")) {
            limit = authLimitPerMinute;
            bucket = "auth";
        } else if (path.startsWith("/api/v1/orders") && "POST".equalsIgnoreCase(request.getMethod())) {
            limit = orderLimitPerMinute;
            bucket = "order";
        }

        if (bucket != null) {
            String key = bucket + ":" + resolveClientIp(request);
            long currentMinute = Instant.now().getEpochSecond() / 60;
            WindowCounter counter = counters.compute(key, (k, existing) -> {
                if (existing == null || existing.minute != currentMinute) {
                    return new WindowCounter(currentMinute, new AtomicInteger(1));
                }
                existing.count.incrementAndGet();
                return existing;
            });
            if (counter.count.get() > limit) {
                response.setStatus(429);
                response.setContentType("application/json");
                response.getWriter().write("{\"success\":false,\"message\":\"Rate limit exceeded. Please wait and try again.\"}");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private String resolveClientIp(HttpServletRequest request) {
        String fwd = request.getHeader("X-Forwarded-For");
        if (fwd != null && !fwd.isBlank()) {
            return fwd.split(",")[0].trim();
        }
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }

    private record WindowCounter(long minute, AtomicInteger count) {}
}
