package com.tradex.execution.repository;

import com.tradex.execution.entity.SimulatedOrderBook;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SimulatedOrderBookRepository extends JpaRepository<SimulatedOrderBook, UUID> {
    Optional<SimulatedOrderBook> findFirstByInstrumentIdOrderBySnapshotSeqDesc(UUID instrumentId);
    Optional<SimulatedOrderBook> findFirstByInstrumentIdAndScenarioCodeIgnoreCaseOrderBySnapshotSeqDesc(UUID instrumentId, String scenarioCode);
    List<SimulatedOrderBook> findBySymbolIgnoreCaseAndExchangeCodeIgnoreCaseOrderBySnapshotSeqDesc(String symbol, String exchangeCode, Pageable pageable);
    List<SimulatedOrderBook> findBySymbolIgnoreCaseAndExchangeCodeIgnoreCaseAndScenarioCodeIgnoreCaseOrderBySnapshotSeqDesc(
            String symbol, String exchangeCode, String scenarioCode, Pageable pageable);
    long countByInstrumentId(UUID instrumentId);
}
