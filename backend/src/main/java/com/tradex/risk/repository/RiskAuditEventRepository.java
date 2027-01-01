package com.tradex.risk.repository;

import com.tradex.risk.entity.RiskAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RiskAuditEventRepository extends JpaRepository<RiskAuditEvent, UUID> {
    List<RiskAuditEvent> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
