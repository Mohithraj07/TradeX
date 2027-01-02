package com.tradex.order.repository;

import com.tradex.order.entity.Trade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TradeRepository extends JpaRepository<Trade, UUID> {
    List<Trade> findByUserIdOrderByExecutedAtDesc(UUID userId);
    List<Trade> findByAccountIdAndUserIdOrderByExecutedAtAsc(UUID accountId, UUID userId);
    Optional<Trade> findByIdAndUserId(UUID id, UUID userId);

    @Query("SELECT COALESCE(SUM(t.realizedPnlInr), 0) FROM Trade t " +
           "WHERE t.accountId = :accountId AND t.userId = :userId AND t.executedAt >= :since")
    BigDecimal sumRealizedPnlSince(
            @Param("accountId") UUID accountId,
            @Param("userId") UUID userId,
            @Param("since") Instant since);
}
