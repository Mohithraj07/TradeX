package com.tradex.backtesting.repository;

import com.tradex.backtesting.entity.SimulationOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface SimulationOrderRepository extends JpaRepository<SimulationOrder, UUID> {
    List<SimulationOrder> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);
}
