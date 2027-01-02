package com.tradex.market.repository;

import com.tradex.market.entity.MarketDataProviderRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MarketDataProviderRepository extends JpaRepository<MarketDataProviderRecord, UUID> {
    Optional<MarketDataProviderRecord> findByCodeIgnoreCase(String code);
    List<MarketDataProviderRecord> findAllByOrderByDataClassificationAscCodeAsc();
}
