package com.tradex.execution.repository;

import com.tradex.execution.entity.OrderFill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OrderFillRepository extends JpaRepository<OrderFill, UUID> {

    List<OrderFill> findByOrderIdOrderByFillSeqAsc(UUID orderId);

    @Query("SELECT COALESCE(MAX(f.fillSeq), 0) FROM OrderFill f WHERE f.orderId = :orderId")
    int findMaxFillSeqByOrderId(@Param("orderId") UUID orderId);
}
