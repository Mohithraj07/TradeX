package com.tradex.market.service;

import com.tradex.market.dto.MarketDataProviderDto;
import com.tradex.market.provider.MarketDataProvider;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Centralized registry for pluggable MarketDataProvider beans.
 * Discovers providers dynamically via Spring injection and exposes capability matching
 * by exchange and symbol without scattering hardcoded provider checks.
 */
@Service
public class MarketDataProviderRegistry {

    private final Map<String, MarketDataProvider> adapters = new ConcurrentHashMap<>();
    private final ProviderHealthService healthService;

    public MarketDataProviderRegistry(List<MarketDataProvider> providers, ProviderHealthService healthService) {
        this.healthService = healthService;
        if (providers != null) {
            for (MarketDataProvider p : providers) {
                if (p != null && p.getProviderName() != null) {
                    adapters.put(p.getProviderName().toUpperCase(), p);
                }
            }
        }
    }

    public void register(MarketDataProvider provider) {
        if (provider != null && provider.getProviderName() != null) {
            adapters.put(provider.getProviderName().toUpperCase(), provider);
        }
    }

    public Optional<MarketDataProvider> findByName(String providerName) {
        if (providerName == null || providerName.isBlank()) return Optional.empty();
        return Optional.ofNullable(adapters.get(providerName.toUpperCase()));
    }

    public List<MarketDataProvider> getRegisteredAdapters() {
        return List.copyOf(adapters.values());
    }

    public List<MarketDataProvider> findSupporting(String exchangeCode, String symbol) {
        return adapters.values().stream()
                .filter(p -> p.supports(exchangeCode, symbol))
                .sorted(Comparator.comparing(MarketDataProvider::getProviderName))
                .toList();
    }

    public Optional<MarketDataProvider> resolveAvailableProvider(String exchangeCode, String symbol) {
        return findSupporting(exchangeCode, symbol).stream()
                .filter(p -> !healthService.isInBackoff(p.getProviderName()))
                .findFirst();
    }

    public List<MarketDataProviderDto> listProviderCatalog() {
        return healthService.listAllProviders();
    }
}
