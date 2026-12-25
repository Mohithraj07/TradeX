package com.tradex.market.repository;

import com.tradex.market.entity.OhlcvCandle;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface OhlcvCandleRepository extends JpaRepository<OhlcvCandle, UUID> {
    List<OhlcvCandle> findByInstrumentIdAndTimeframeOrderByOpenTimeAsc(UUID instrumentId, String timeframe);
    boolean existsByInstrumentIdAndTimeframe(UUID instrumentId, String timeframe);
}
