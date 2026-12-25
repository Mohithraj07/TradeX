package com.tradex.backtesting.repository;

import com.tradex.backtesting.entity.SimulationSession;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SimulationSessionRepository extends JpaRepository<SimulationSession, UUID> {
    List<SimulationSession> findByUserIdOrderByUpdatedAtDesc(UUID userId);
    Optional<SimulationSession> findByIdAndUserId(UUID id, UUID userId);
}
