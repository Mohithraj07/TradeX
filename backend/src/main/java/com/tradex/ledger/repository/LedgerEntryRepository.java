package com.tradex.ledger.repository;

import com.tradex.ledger.entity.LedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {
    Page<LedgerEntry> findByUserIdAndAccountIdOrderByCreatedAtDesc(UUID userId, UUID accountId, Pageable pageable);
    List<LedgerEntry> findByEntryGroupId(UUID entryGroupId);
    List<LedgerEntry> findByAccountIdAndUserIdAndReferenceTypeInOrderByCreatedAtAsc(
            UUID accountId, UUID userId, List<String> referenceTypes);
}
