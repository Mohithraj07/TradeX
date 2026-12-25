package com.tradex.market.repository;

import com.tradex.market.entity.MarketQuote;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MarketQuoteRepository extends JpaRepository<MarketQuote, UUID> {
    Optional<MarketQuote> findByInstrumentId(UUID instrumentId);
    Optional<MarketQuote> findFirstBySymbolIgnoreCaseOrderByUpdatedAtDesc(String symbol);
    Optional<MarketQuote> findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase(String symbol, String exchangeCode);
    List<MarketQuote> findByExchangeCodeIgnoreCase(String exchangeCode);
}
