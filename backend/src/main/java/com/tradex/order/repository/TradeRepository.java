package com.tradex.order.repository;

import com.tradex.order.entity.Trade;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TradeRepository extends JpaRepository<Trade, UUID> {
    List<Trade> findByUserIdOrderByExecutedAtDesc(UUID userId);
    Optional<Trade> findByIdAndUserId(UUID id, UUID userId);
}
