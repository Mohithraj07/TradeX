package com.tradex.market.provider;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/**
 * Free public Coinbase spot price API adapter (no API key, no credit card required).
 * Falls back gracefully to Optional.empty() when offline or rate-limited.
 */
@Component
public class CoinbaseCryptoProvider implements MarketDataProvider {

    private final boolean enabled;
    private final String baseUrl;
    private final RestClient restClient;

    public CoinbaseCryptoProvider(
            @Value("${tradex.providers.crypto.enabled:true}") boolean enabled,
            @Value("${tradex.providers.crypto.base-url:https://api.coinbase.com/v2}") String baseUrl) {
        this.enabled = enabled;
        this.baseUrl = baseUrl;
        this.restClient = RestClient.create();
    }

    @Override
    public String getProviderName() {
        return "COINBASE_PUBLIC_SPOT";
    }

    @Override
    public boolean supports(String exchangeCode, String symbol) {
        return "CRYPTO".equalsIgnoreCase(exchangeCode);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Optional<BigDecimal> fetchLatestPrice(String symbol, String currency) {
        if (!enabled) return Optional.empty();
        try {
            String pair = symbol.toUpperCase().replace("-USD", "") + "-USD";
            Map<String, Object> body = restClient.get()
                    .uri(baseUrl + "/prices/" + pair + "/spot")
                    .retrieve()
                    .body(Map.class);
            if (body != null && body.get("data") instanceof Map<?, ?> data) {
                Object amount = data.get("amount");
                if (amount != null) {
                    return Optional.of(new BigDecimal(amount.toString()));
                }
            }
        } catch (Exception ignored) {
            return Optional.empty();
        }
        return Optional.empty();
    }
}
