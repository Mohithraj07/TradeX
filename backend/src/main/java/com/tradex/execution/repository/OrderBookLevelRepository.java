package com.tradex.execution.repository;

import com.tradex.execution.entity.OrderBookLevel;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OrderBookLevelRepository extends JpaRepository<OrderBookLevel, UUID> {

    List<OrderBookLevel> findByOrderBookIdOrderBySideAscLevelIndexAsc(UUID orderBookId);

    List<OrderBookLevel> findByOrderBookIdAndSideOrderByLevelIndexAsc(UUID orderBookId, String side);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM OrderBookLevel l WHERE l.orderBookId = :bookId AND l.side = :side ORDER BY l.levelIndex ASC")
    List<OrderBookLevel> findByOrderBookIdAndSideForUpdate(@Param("bookId") UUID bookId, @Param("side") String side);
}
