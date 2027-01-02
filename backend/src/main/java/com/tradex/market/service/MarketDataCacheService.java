package com.tradex.market.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Fail-open Redis cache layer for market-data payloads.
 * - Uses namespaced keys to avoid collisions across asset classes, exchanges, and providers.
 * - If Redis is disabled, unreachable, throws read/write errors, or returns malformed JSON,
 *   the request falls through gracefully to the underlying DB/provider supplier without failing.
 */
@Service
public class MarketDataCacheService {

    private static final Logger log = LoggerFactory.getLogger(MarketDataCacheService.class);
    private static final String KEY_PREFIX = "tradex:v13:md:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final boolean redisEnabled;
    private final Duration quoteTtl;
    private final Duration indexTtl;
    private final Duration candleTtl;
    private final Duration providerTtl;

    public MarketDataCacheService(
            @Autowired(required = false) StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            @Value("${tradex.cache.redis-enabled:false}") boolean redisEnabled,
            @Value("${tradex.cache.ttl.quote-seconds:10}") long quoteTtlSeconds,
            @Value("${tradex.cache.ttl.index-seconds:60}") long indexTtlSeconds,
            @Value("${tradex.cache.ttl.candle-seconds:300}") long candleTtlSeconds,
            @Value("${tradex.cache.ttl.provider-seconds:15}") long providerTtlSeconds) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.redisEnabled = redisEnabled;
        this.quoteTtl = Duration.ofSeconds(Math.max(1L, quoteTtlSeconds));
        this.indexTtl = Duration.ofSeconds(Math.max(1L, indexTtlSeconds));
        this.candleTtl = Duration.ofSeconds(Math.max(1L, candleTtlSeconds));
        this.providerTtl = Duration.ofSeconds(Math.max(1L, providerTtlSeconds));
    }

    /**
     * Backward-compatible 3-dimension cache key (delegates to 5-dimension builder with defaults).
     */
    public String namespaceKey(String namespace, String exchange, String symbol) {
        return namespaceKey(namespace, "default", "all", exchange, symbol);
    }

    /**
     * Full 5-dimension deterministic cache key preventing collisions across providers,
     * asset classes, exchanges, namespaces, and symbols.
     */
    public String namespaceKey(String namespace, String provider, String assetClass, String exchange, String symbol) {
        return KEY_PREFIX
                + safeSegment(namespace) + ":"
                + safeSegment(provider) + ":"
                + safeSegment(assetClass) + ":"
                + safeSegment(exchange) + ":"
                + safeSegment(symbol);
    }

    public <T> Optional<T> get(String key, TypeReference<T> typeRef) {
        if (!redisEnabled || redisTemplate == null) return Optional.empty();
        try {
            String raw = redisTemplate.opsForValue().get(key);
            if (raw == null || raw.isBlank()) return Optional.empty();
            return Optional.of(objectMapper.readValue(raw, typeRef));
        } catch (Exception ex) {
            log.warn("Redis cache read failed (fail-open) for key={}: {}", key, ex.getMessage());
            return Optional.empty();
        }
    }

    public void put(String key, Object value, Duration ttl) {
        if (!redisEnabled || redisTemplate == null || value == null) return;
        try {
            String json = objectMapper.writeValueAsString(value);
            redisTemplate.opsForValue().set(key, json, ttl);
        } catch (Exception ex) {
            log.warn("Redis cache write failed (fail-open) for key={}: {}", key, ex.getMessage());
        }
    }

    public <T> T getOrLoad(String key, TypeReference<T> typeRef, Duration ttl, Supplier<T> loader) {
        Optional<T> cached = get(key, typeRef);
        if (cached.isPresent()) {
            return cached.get();
        }
        T loaded = loader.get();
        if (loaded != null) {
            put(key, loaded, ttl);
        }
        return loaded;
    }

    public Duration getQuoteTtl() { return quoteTtl; }
    public Duration getIndexTtl() { return indexTtl; }
    public Duration getCandleTtl() { return candleTtl; }
    public Duration getProviderTtl() { return providerTtl; }
    public boolean isRedisEnabled() { return redisEnabled; }

    private String safeSegment(String s) {
        if (s == null || s.isBlank()) return "all";
        return s.trim().toLowerCase().replaceAll("[^a-z0-9_.-]", "_");
    }
}
