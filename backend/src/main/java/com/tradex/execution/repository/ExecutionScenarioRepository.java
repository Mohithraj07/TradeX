package com.tradex.execution.repository;

import com.tradex.execution.entity.ExecutionScenario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExecutionScenarioRepository extends JpaRepository<ExecutionScenario, UUID> {
    Optional<ExecutionScenario> findByCodeIgnoreCase(String code);
    List<ExecutionScenario> findByActiveTrueOrderByCodeAsc();
}
