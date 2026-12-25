package com.tradex.market.provider;

import java.math.BigDecimal;
import java.util.Optional;

public interface MarketDataProvider {
    String getProviderName();
    boolean supports(String exchangeCode, String symbol);
    Optional<BigDecimal> fetchLatestPrice(String symbol, String currency);
}
