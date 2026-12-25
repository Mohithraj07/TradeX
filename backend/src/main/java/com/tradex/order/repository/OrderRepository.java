package com.tradex.order.repository;

import com.tradex.common.enums.OrderStatus;
import com.tradex.order.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {
    List<Order> findByUserIdOrderByCreatedAtDesc(UUID userId);
    Optional<Order> findByIdAndUserId(UUID id, UUID userId);
    Optional<Order> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);
    List<Order> findByStatusIn(List<OrderStatus> statuses);
}
