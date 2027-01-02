package com.tradex.alert.repository;

import com.tradex.alert.entity.PriceAlert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PriceAlertRepository extends JpaRepository<PriceAlert, UUID> {
    List<PriceAlert> findByUserIdOrderByCreatedAtDesc(UUID userId);
    Optional<PriceAlert> findByIdAndUserId(UUID id, UUID userId);
    List<PriceAlert> findByEnabledTrue();
    List<PriceAlert> findByUserIdAndEnabledTrue(UUID userId);
}
