package com.tradex.execution.repository;

import com.tradex.execution.entity.ExecutionDeadLetter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExecutionDeadLetterRepository extends JpaRepository<ExecutionDeadLetter, UUID> {
    Optional<ExecutionDeadLetter> findFirstByOrderIdAndResolvedFalse(UUID orderId);
    List<ExecutionDeadLetter> findByResolvedFalseOrderByLastAttemptAtDesc();
}
