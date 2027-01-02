package com.tradex.market.service;

import com.tradex.market.dto.MarketDataProviderDto;
import com.tradex.market.entity.MarketDataProviderRecord;
import com.tradex.market.repository.MarketDataProviderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Tracks real retrieval health for market-data providers without fabricating HEALTHY states.
 * Uses explicit REQUIRES_NEW transactions so provider failures never roll back caller workflows.
 * Sanitizes error summaries to avoid leaking internal stack traces, URLs with tokens, or secrets.
 */
@Service
public class ProviderHealthService {

    public static final String HEALTHY = "HEALTHY";
    public static final String DEGRADED = "DEGRADED";
    public static final String UNAVAILABLE = "UNAVAILABLE";
    public static final String DISABLED = "DISABLED";
    public static final String UNKNOWN = "UNKNOWN";

    private static final Logger log = LoggerFactory.getLogger(ProviderHealthService.class);
    private static final int UNAVAILABLE_THRESHOLD = 3;
    private static final int MAX_ERROR_LEN = 180;

    private final MarketDataProviderRepository repository;
    private final TransactionTemplate requiresNewTx;

    public ProviderHealthService(
            MarketDataProviderRepository repository,
            PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void ensureSeededIfEmpty() {
        requiresNewTx.executeWithoutResult(status -> {
            if (repository.count() > 0) return;
            List<MarketDataProviderRecord> defaults = List.of(
                    buildRecord("COINBASE_PUBLIC_SPOT", "Coinbase Public Spot", "CRYPTO_SPOT",
                            "CRYPTO", "CRYPTO", "LIVE", true,
                            "Free public REST API; poll interval 15-20s with backoff."),
                    buildRecord("FRANKFURTER_ECB", "Frankfurter ECB FX", "FX_REFERENCE",
                            "FX", "GLOBAL_FX", "HISTORICAL", true,
                            "Free ECB daily reference rates; poll interval 1h."),
                    buildRecord("SIMULATED_ENGINE", "TradeX Simulated Equity Feed", "EQUITY_SIMULATED",
                            "EQUITY,INDEX", "NSE,BSE,NASDAQ,NYSE", "SIMULATED", true,
                            "Local synthetic random-walk simulator; not real exchange data."),
                    buildRecord("SIMULATED_DEPTH", "TradeX Synthetic L2 Depth", "DEPTH_SIMULATED",
                            "EQUITY,CRYPTO", "NSE,BSE,NASDAQ,NYSE,CRYPTO", "SIMULATED", true,
                            "Local deterministic 5-level synthetic order book.")
            );
            repository.saveAllAndFlush(defaults);
        });
    }

    public void setEnabled(String code, boolean enabled) {
        ensureSeededIfEmpty();
        requiresNewTx.executeWithoutResult(status -> repository.findByCodeIgnoreCase(code).ifPresent(r -> {
            if (r.isEnabled() == enabled && (enabled ? !DISABLED.equals(r.getHealthStatus()) : DISABLED.equals(r.getHealthStatus()))) {
                return; // Idempotent: avoid unnecessary DB write on startup
            }
            r.setEnabled(enabled);
            if (!enabled) {
                r.setHealthStatus(DISABLED);
                r.setLastErrorSummary("Provider disabled by configuration");
            } else if (DISABLED.equals(r.getHealthStatus())) {
                r.setHealthStatus(UNKNOWN);
                r.setLastErrorSummary(null);
            }
            repository.save(r);
        }));
    }

    public void recordDegraded(String code, String rawReason) {
        try {
            ensureSeededIfEmpty();
            requiresNewTx.executeWithoutResult(status -> repository.findByCodeIgnoreCase(code).ifPresent(r -> {
                if (!r.isEnabled()) {
                    r.setHealthStatus(DISABLED);
                    repository.save(r);
                    return;
                }
                r.setHealthStatus(DEGRADED);
                r.setLastSuccessAt(Instant.now());
                r.setLastFailureAt(Instant.now());
                r.setLastErrorSummary(sanitizeError(rawReason));
                r.setBackoffUntil(null);
                repository.save(r);
            }));
        } catch (Exception ex) {
            log.warn("Unable to persist provider degraded state for {}: {}", code, ex.getMessage());
        }
    }

    public boolean isInBackoff(String code) {
        Optional<MarketDataProviderRecord> opt = repository.findByCodeIgnoreCase(code);
        if (opt.isEmpty()) return false;
        MarketDataProviderRecord r = opt.get();
        if (!r.isEnabled()) return true;
        return r.getBackoffUntil() != null && Instant.now().isBefore(r.getBackoffUntil());
    }

    public void recordSuccess(String code) {
        try {
            ensureSeededIfEmpty();
            requiresNewTx.executeWithoutResult(status -> repository.findByCodeIgnoreCase(code).ifPresent(r -> {
                if (!r.isEnabled()) {
                    r.setHealthStatus(DISABLED);
                } else {
                    r.setHealthStatus(HEALTHY);
                    r.setConsecutiveFailures(0);
                    r.setBackoffUntil(null);
                    r.setLastErrorSummary(null);
                    r.setLastSuccessAt(Instant.now());
                }
                repository.save(r);
            }));
        } catch (Exception ex) {
            log.warn("Unable to persist provider success for {}: {}", code, ex.getMessage());
        }
    }

    public void recordFailure(String code, String rawReason) {
        try {
            ensureSeededIfEmpty();
            requiresNewTx.executeWithoutResult(status -> repository.findByCodeIgnoreCase(code).ifPresent(r -> {
                if (!r.isEnabled()) {
                    r.setHealthStatus(DISABLED);
                    repository.save(r);
                    return;
                }
                int fails = r.getConsecutiveFailures() + 1;
                r.setConsecutiveFailures(fails);
                r.setLastFailureAt(Instant.now());
                r.setLastErrorSummary(sanitizeError(rawReason));
                r.setHealthStatus(fails >= UNAVAILABLE_THRESHOLD ? UNAVAILABLE : DEGRADED);
                long backoffSeconds = Math.min(300L, 15L * (1L << Math.min(fails - 1, 5)));
                r.setBackoffUntil(Instant.now().plus(Duration.ofSeconds(backoffSeconds)));
                repository.save(r);
            }));
        } catch (Exception ex) {
            log.warn("Unable to persist provider failure for {}: {}", code, ex.getMessage());
        }
    }

    public List<MarketDataProviderDto> listAllProviders() {
        ensureSeededIfEmpty();
        return repository.findAllByOrderByDataClassificationAscCodeAsc().stream()
                .map(this::toDto)
                .toList();
    }

    public MarketDataProviderDto toDto(MarketDataProviderRecord r) {
        String effectiveHealth = r.isEnabled() ? r.getHealthStatus() : DISABLED;
        String statusMsg = switch (effectiveHealth) {
            case HEALTHY -> "Last retrieval succeeded";
            case DISABLED -> "Disabled by configuration";
            case UNKNOWN -> "Registered; awaiting first live retrieval check";
            default -> r.getLastErrorSummary() != null ? r.getLastErrorSummary() : "Temporary provider issue";
        };
        return new MarketDataProviderDto(
                r.getCode(),
                r.getDisplayName(),
                r.getCategory(),
                splitCsv(r.getAssetClasses()),
                splitCsv(r.getSupportedExchanges()),
                r.getDataClassification(),
                r.isEnabled(),
                effectiveHealth,
                r.getConsecutiveFailures(),
                r.getLastSuccessAt(),
                r.getLastFailureAt(),
                statusMsg,
                r.getRateLimitNote()
        );
    }

    public String sanitizeError(String raw) {
        if (raw == null || raw.isBlank()) return "Upstream retrieval failed";
        String cleaned = raw
                .replaceAll("(?i)(api[_-]?key|token|secret|password|authorization)=[^\\s&]+", "$1=[REDACTED]")
                .replaceAll("https?://\\S+", "[URL]")
                .replaceAll("[\\r\\n\\t]+", " ")
                .trim();
        return cleaned.length() > MAX_ERROR_LEN ? cleaned.substring(0, MAX_ERROR_LEN) + "..." : cleaned;
    }

    private List<String> splitCsv(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private MarketDataProviderRecord buildRecord(String code, String name, String category,
                                                 String assetClasses, String exchanges,
                                                 String classification, boolean enabled, String note) {
        MarketDataProviderRecord r = new MarketDataProviderRecord();
        r.setCode(code);
        r.setDisplayName(name);
        r.setCategory(category);
        r.setAssetClasses(assetClasses);
        r.setSupportedExchanges(exchanges);
        r.setDataClassification(classification);
        r.setEnabled(enabled);
        r.setHealthStatus(enabled ? UNKNOWN : DISABLED);
        r.setRateLimitNote(note);
        return r;
    }
}
