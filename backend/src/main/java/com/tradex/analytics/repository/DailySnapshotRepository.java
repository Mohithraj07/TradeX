package com.tradex.analytics.repository;

import com.tradex.analytics.entity.DailySnapshot;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DailySnapshotRepository extends JpaRepository<DailySnapshot, UUID> {
    Optional<DailySnapshot> findByAccountIdAndSnapshotDate(UUID accountId, LocalDate snapshotDate);

    List<DailySnapshot> findByAccountIdAndUserIdOrderBySnapshotDateAsc(UUID accountId, UUID userId);

    List<DailySnapshot> findByAccountIdAndUserIdAndSnapshotDateBetweenOrderBySnapshotDateAsc(
            UUID accountId, UUID userId, LocalDate from, LocalDate to, Pageable pageable);

    Optional<DailySnapshot> findFirstByAccountIdAndSnapshotDateBeforeOrderBySnapshotDateDesc(
            UUID accountId, LocalDate beforeDate);
}
