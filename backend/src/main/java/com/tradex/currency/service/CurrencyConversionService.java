package com.tradex.currency.service;

import com.tradex.currency.entity.FxRate;
import com.tradex.currency.repository.FxRateRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class CurrencyConversionService {

    private final FxRateRepository fxRateRepository;
    private final com.tradex.market.service.ProviderHealthService providerHealthService;
    private final boolean fxEnabled;
    private final String fxBaseUrl;
    private final RestClient restClient;

    public CurrencyConversionService(
            FxRateRepository fxRateRepository,
            com.tradex.market.service.ProviderHealthService providerHealthService,
            @Value("${tradex.providers.fx.enabled:true}") boolean fxEnabled,
            @Value("${tradex.providers.fx.base-url:https://api.frankfurter.dev/v1}") String fxBaseUrl) {
        this.fxRateRepository = fxRateRepository;
        this.providerHealthService = providerHealthService;
        this.fxEnabled = fxEnabled;
        this.fxBaseUrl = fxBaseUrl;
        this.restClient = RestClient.create();
    }

    /**
     * P1-L-3: Initialize provider enabled state after application startup instead of inside constructor.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void initializeProviderState() {
        try {
            providerHealthService.setEnabled("FRANKFURTER_ECB", fxEnabled);
        } catch (Exception ignored) {
            // Do not crash startup or fabricate health if DB is temporarily unavailable
        }
    }

    public BigDecimal getRateToInr(String currency) {
        if (currency == null || "INR".equalsIgnoreCase(currency)) {
            return BigDecimal.ONE;
        }
        String normalized = "USDT".equalsIgnoreCase(currency) ? "USD" : currency.toUpperCase();
        return fxRateRepository.findByBaseCurrencyIgnoreCaseAndQuoteCurrencyIgnoreCase(normalized, "INR")
                .map(FxRate::getRate)
                .orElse(new BigDecimal("84.50000000"));
    }

    public BigDecimal convertToInr(BigDecimal amount, String currency) {
        if (amount == null) return BigDecimal.ZERO;
        return amount.multiply(getRateToInr(currency)).setScale(4, RoundingMode.HALF_UP);
    }

    public List<FxRate> getAllRates() {
        return fxRateRepository.findAll();
    }

    @PostConstruct
    @Scheduled(fixedDelayString = "${tradex.providers.fx.poll-interval-ms:3600000}", initialDelay = 60000)
    @SuppressWarnings("unchecked")
    public void refreshUsdInrFromFrankfurter() {
        if (!fxEnabled) {
            providerHealthService.setEnabled("FRANKFURTER_ECB", false);
            return;
        }
        if (providerHealthService.isInBackoff("FRANKFURTER_ECB")) {
            return;
        }
        try {
            Map<String, Object> body = restClient.get()
                    .uri(fxBaseUrl + "/latest?from=USD&to=INR")
                    .retrieve()
                    .body(Map.class);
            if (body != null && body.get("rates") instanceof Map<?, ?> rates) {
                Object inrObj = rates.get("INR");
                if (inrObj != null) {
                    BigDecimal rate = new BigDecimal(inrObj.toString()).setScale(8, RoundingMode.HALF_UP);
                    upsertRate("USD", "INR", rate, "FRANKFURTER_ECB", "DAILY_REFERENCE");
                    BigDecimal inv = BigDecimal.ONE.divide(rate, 8, RoundingMode.HALF_UP);
                    upsertRate("INR", "USD", inv, "FRANKFURTER_ECB", "DAILY_REFERENCE");
                    providerHealthService.recordSuccess("FRANKFURTER_ECB");
                    return;
                }
            }
            providerHealthService.recordFailure("FRANKFURTER_ECB", "Missing USD/INR rate in response");
        } catch (Exception ex) {
            providerHealthService.recordFailure("FRANKFURTER_ECB", ex.getMessage());
        }
    }

    private void upsertRate(String base, String quote, BigDecimal rate, String source, String freshness) {
        FxRate fx = fxRateRepository.findByBaseCurrencyIgnoreCaseAndQuoteCurrencyIgnoreCase(base, quote)
                .orElseGet(FxRate::new);
        fx.setBaseCurrency(base);
        fx.setQuoteCurrency(quote);
        fx.setRate(rate);
        fx.setSource(source);
        fx.setFreshness(freshness);
        fx.setFetchedAt(Instant.now());
        fxRateRepository.save(fx);
    }
}
