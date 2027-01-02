package com.tradex.alert.repository;

import com.tradex.alert.entity.AlertEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AlertEventRepository extends JpaRepository<AlertEvent, UUID> {
    Page<AlertEvent> findByUserIdOrderByTriggeredAtDesc(UUID userId, Pageable pageable);
    boolean existsByAlertIdAndEventDedupKey(UUID alertId, String eventDedupKey);
}
