package com.tradex.execution.charges;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface ChargeConfigurationRepository extends JpaRepository<ChargeConfiguration, UUID> {
    Optional<ChargeConfiguration> findByExchangeCodeIgnoreCaseAndTradeSegmentIgnoreCase(String exchange, String segment);
}
