package com.tradex.market;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradex.market.dto.MarketDataProviderDto;
import com.tradex.market.entity.MarketDataProviderRecord;
import com.tradex.market.provider.CoinbaseCryptoProvider;
import com.tradex.market.provider.MarketDataProvider;
import com.tradex.market.repository.MarketDataProviderRepository;
import com.tradex.market.service.MarketDataCacheService;
import com.tradex.market.service.MarketDataProviderRegistry;
import com.tradex.market.service.ProviderHealthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class MarketDataInfrastructureTest {

    @Autowired private MarketDataProviderRegistry registry;
    @Autowired private ProviderHealthService healthService;
    @Autowired private MarketDataProviderRepository providerRepository;
    @Autowired private CoinbaseCryptoProvider coinbaseCryptoProvider;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void registryDiscoversCoinbaseAndMatchesCapabilities() {
        assertThat(registry.findByName("COINBASE_PUBLIC_SPOT")).isPresent();
        assertThat(coinbaseCryptoProvider.supports("CRYPTO", "BTC")).isTrue();
        assertThat(coinbaseCryptoProvider.supports("NSE", "RELIANCE")).isFalse();

        MarketDataProvider custom = new MarketDataProvider() {
            @Override public String getProviderName() { return "CUSTOM_TEST_PROVIDER"; }
            @Override public boolean supports(String exchangeCode, String symbol) { return "TESTEX".equals(exchangeCode); }
            @Override public Optional<BigDecimal> fetchLatestPrice(String symbol, String currency) { return Optional.of(BigDecimal.TEN); }
        };
        registry.register(custom);
        assertThat(registry.findSupporting("TESTEX", "FOO")).extracting(MarketDataProvider::getProviderName)
                .containsExactly("CUSTOM_TEST_PROVIDER");
    }

    @Test
    void healthServiceTracksTransitionsSanitizesErrorsAndRespectsDisabledState() {
        healthService.ensureSeededIfEmpty();
        List<MarketDataProviderDto> catalog = healthService.listAllProviders();
        assertThat(catalog).hasSizeGreaterThanOrEqualTo(4);

        // Simulated NSE/BSE provider must NEVER be labeled LIVE
        MarketDataProviderDto sim = catalog.stream()
                .filter(p -> "SIMULATED_ENGINE".equals(p.code())).findFirst().orElseThrow();
        assertThat(sim.dataClassification()).isEqualTo("SIMULATED");

        // Error sanitization strips secrets & URLs
        String cleaned = healthService.sanitizeError("Failed https://secret.example.com?apiKey=abc123&token=xyz999");
        assertThat(cleaned).doesNotContain("abc123").doesNotContain("xyz999").doesNotContain("https://");

        // Failure transitions: 1st/2nd -> DEGRADED, 3rd -> UNAVAILABLE, success -> HEALTHY
        healthService.setEnabled("FRANKFURTER_ECB", true);
        MarketDataProviderRecord r = providerRepository.findByCodeIgnoreCase("FRANKFURTER_ECB").orElseThrow();
        r.setConsecutiveFailures(0);
        r.setHealthStatus("UNKNOWN");
        r.setBackoffUntil(null);
        providerRepository.save(r);

        healthService.recordFailure("FRANKFURTER_ECB", "Timeout");
        assertThat(providerRepository.findByCodeIgnoreCase("FRANKFURTER_ECB").orElseThrow().getHealthStatus())
                .isEqualTo("DEGRADED");
        healthService.recordFailure("FRANKFURTER_ECB", "Timeout 2");
        healthService.recordFailure("FRANKFURTER_ECB", "Timeout 3");
        assertThat(providerRepository.findByCodeIgnoreCase("FRANKFURTER_ECB").orElseThrow().getHealthStatus())
                .isEqualTo("UNAVAILABLE");
        assertThat(healthService.isInBackoff("FRANKFURTER_ECB")).isTrue();

        healthService.recordSuccess("FRANKFURTER_ECB");
        MarketDataProviderRecord recovered = providerRepository.findByCodeIgnoreCase("FRANKFURTER_ECB").orElseThrow();
        assertThat(recovered.getHealthStatus()).isEqualTo("HEALTHY");
        assertThat(recovered.getConsecutiveFailures()).isZero();
        assertThat(recovered.getLastSuccessAt()).isNotNull();

        // Disabled state
        healthService.setEnabled("FRANKFURTER_ECB", false);
        assertThat(providerRepository.findByCodeIgnoreCase("FRANKFURTER_ECB").orElseThrow().getHealthStatus())
                .isEqualTo("DISABLED");
        healthService.setEnabled("FRANKFURTER_ECB", true);
    }

    @Test
    @SuppressWarnings("unchecked")
    void cacheServiceSupportsHitMissMalformedJsonAndFailOpenOnRedisErrors() throws Exception {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);

        MarketDataCacheService cache = new MarketDataCacheService(redis, objectMapper, true, 10, 60, 300, 15);
        String key = cache.namespaceKey("quotes", "NSE", "RELIANCE");
        assertThat(key).isEqualTo("tradex:v13:md:quotes:default:all:nse:reliance");

        // P1-L-2: 5-dimension isolation prevents collisions across providers/asset classes/exchanges
        String coinbaseKey = cache.namespaceKey("quotes", "COINBASE", "CRYPTO", "CRYPTO", "BTC");
        String krakenKey = cache.namespaceKey("quotes", "KRAKEN", "CRYPTO", "CRYPTO", "BTC");
        assertThat(coinbaseKey).isEqualTo("tradex:v13:md:quotes:coinbase:crypto:crypto:btc");
        assertThat(krakenKey).isEqualTo("tradex:v13:md:quotes:kraken:crypto:crypto:btc");
        assertThat(coinbaseKey).isNotEqualTo(krakenKey);
        assertThat(cache.namespaceKey("quotes", "SIM", "EQUITY", "NSE", "RELIANCE"))
                .isNotEqualTo(cache.namespaceKey("quotes", "SIM", "EQUITY", "BSE", "RELIANCE"));

        // Cache hit
        when(ops.get(key)).thenReturn("[\"cached\"]");
        AtomicInteger loads = new AtomicInteger();
        List<String> hit = cache.getOrLoad(key, new TypeReference<>() {}, Duration.ofSeconds(10), () -> {
            loads.incrementAndGet();
            return List.of("fresh");
        });
        assertThat(hit).containsExactly("cached");
        assertThat(loads.get()).isZero();

        // Cache miss -> loads & writes
        when(ops.get(key)).thenReturn(null);
        List<String> miss = cache.getOrLoad(key, new TypeReference<>() {}, Duration.ofSeconds(10), () -> {
            loads.incrementAndGet();
            return List.of("loaded");
        });
        assertThat(miss).containsExactly("loaded");
        assertThat(loads.get()).isEqualTo(1);
        verify(ops).set(eq(key), anyString(), eq(Duration.ofSeconds(10)));

        // Malformed JSON -> fail open to loader
        when(ops.get(key)).thenReturn("{not-valid-json");
        List<String> malformed = cache.getOrLoad(key, new TypeReference<>() {}, Duration.ofSeconds(10), () -> List.of("fallback"));
        assertThat(malformed).containsExactly("fallback");

        // Redis read & write throw -> fail open without exception
        when(ops.get(key)).thenThrow(new RuntimeException("Redis down"));
        doThrow(new RuntimeException("Redis write failed")).when(ops).set(anyString(), anyString(), any(Duration.class));
        List<String> outage = cache.getOrLoad(key, new TypeReference<>() {}, Duration.ofSeconds(10), () -> List.of("db-value"));
        assertThat(outage).containsExactly("db-value");
    }

    @Test
    void cacheServiceDisabledModeBypassesRedisCompletely() {
        MarketDataCacheService disabled = new MarketDataCacheService(null, objectMapper, false, 10, 60, 300, 15);
        assertThat(disabled.isRedisEnabled()).isFalse();
        String val = disabled.getOrLoad("k", new TypeReference<>() {}, Duration.ofSeconds(5), () -> "direct");
        assertThat(val).isEqualTo("direct");
    }

    @Test
    void partialPollRecordsDegradedStatusWithoutTrippingBackoff() {
        healthService.ensureSeededIfEmpty();
        healthService.setEnabled("COINBASE_PUBLIC_SPOT", true);
        healthService.recordDegraded("COINBASE_PUBLIC_SPOT", "Partial poll success: 1/5 pairs");
        MarketDataProviderRecord r = providerRepository.findByCodeIgnoreCase("COINBASE_PUBLIC_SPOT").orElseThrow();
        assertThat(r.getHealthStatus()).isEqualTo("DEGRADED");
        assertThat(r.getBackoffUntil()).isNull();
        assertThat(r.getLastErrorSummary()).contains("1/5");
        healthService.recordSuccess("COINBASE_PUBLIC_SPOT");
    }

    @Test
    void currencyConversionServiceConstructorPerformsZeroDatabaseWrites() {
        ProviderHealthService mockHealth = mock(ProviderHealthService.class);
        new com.tradex.currency.service.CurrencyConversionService(null, mockHealth, true, "https://api.frankfurter.dev/v1");
        verifyNoInteractions(mockHealth);
    }
}
