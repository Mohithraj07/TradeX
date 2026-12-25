package com.tradex.currency.repository;

import com.tradex.currency.entity.FxRate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface FxRateRepository extends JpaRepository<FxRate, UUID> {
    Optional<FxRate> findByBaseCurrencyIgnoreCaseAndQuoteCurrencyIgnoreCase(String base, String quote);
}
