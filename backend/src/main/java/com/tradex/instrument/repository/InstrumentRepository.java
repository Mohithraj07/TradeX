package com.tradex.instrument.repository;

import com.tradex.instrument.entity.Instrument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InstrumentRepository extends JpaRepository<Instrument, UUID> {
    Optional<Instrument> findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase(String symbol, String exchangeCode);
    Optional<Instrument> findFirstBySymbolIgnoreCase(String symbol);
    List<Instrument> findByExchangeCodeIgnoreCaseOrderBySymbolAsc(String exchangeCode);
    List<Instrument> findByAssetClassCodeIgnoreCaseOrderBySymbolAsc(String assetClassCode);
    List<Instrument> findByIndexTrueOrderByExchangeCodeAscSymbolAsc();

    @Query("SELECT i FROM Instrument i WHERE " +
            "(:exchange IS NULL OR UPPER(i.exchangeCode) = UPPER(:exchange)) AND " +
            "(:assetClass IS NULL OR UPPER(i.assetClassCode) = UPPER(:assetClass)) AND " +
            "(:q IS NULL OR LOWER(i.symbol) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(i.displayName) LIKE LOWER(CONCAT('%', :q, '%'))) " +
            "ORDER BY i.index DESC, i.exchangeCode ASC, i.symbol ASC")
    List<Instrument> search(@Param("q") String q,
                            @Param("exchange") String exchange,
                            @Param("assetClass") String assetClass);
}
