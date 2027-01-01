package com.tradex.portfolio.repository;

import com.tradex.portfolio.entity.Holding;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HoldingRepository extends JpaRepository<Holding, UUID> {
    List<Holding> findByUserIdAndAccountIdOrderBySymbolAsc(UUID userId, UUID accountId);
    Optional<Holding> findByAccountIdAndInstrumentId(UUID accountId, UUID instrumentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM Holding h WHERE h.accountId = :accountId AND h.instrumentId = :instrumentId")
    Optional<Holding> findByAccountIdAndInstrumentIdForUpdate(
            @Param("accountId") UUID accountId,
            @Param("instrumentId") UUID instrumentId);
}
