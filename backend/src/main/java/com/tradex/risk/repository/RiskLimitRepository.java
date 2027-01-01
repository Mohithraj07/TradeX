package com.tradex.risk.repository;

import com.tradex.risk.entity.RiskLimit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RiskLimitRepository extends JpaRepository<RiskLimit, UUID> {
    Optional<RiskLimit> findByAccountIdAndUserId(UUID accountId, UUID userId);
}
