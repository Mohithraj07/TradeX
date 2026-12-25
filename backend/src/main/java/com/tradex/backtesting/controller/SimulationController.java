package com.tradex.backtesting.controller;

import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.exception.TradeXException;
import com.tradex.common.response.ApiResponse;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.market.entity.OhlcvCandle;
import com.tradex.market.repository.OhlcvCandleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Historical Trading Simulation (Bar-by-Bar Replay) Controller.
 * Strictly prevents look-ahead bias by only returning candles up to currentBarIndex.
 */
@RestController
@RequestMapping("/api/v1/simulation")
public class SimulationController {

    private final InstrumentRepository instrumentRepository;
    private final OhlcvCandleRepository candleRepository;
    private final Map<UUID, SimSession> sessions = new ConcurrentHashMap<>();

    public SimulationController(InstrumentRepository instrumentRepository, OhlcvCandleRepository candleRepository) {
        this.instrumentRepository = instrumentRepository;
        this.candleRepository = candleRepository;
    }

    @PostMapping("/sessions")
    public ApiResponse<Map<String, Object>> createSession(@RequestBody Map<String, Object> body) {
        UUID userId = SecurityUtils.currentUserId();
        String symbol = body.getOrDefault("symbol", "RELIANCE").toString();
        String exchange = body.getOrDefault("exchangeCode", "NSE").toString();
        BigDecimal capital = new BigDecimal(body.getOrDefault("startingCapital", "1000000").toString());

        Instrument inst = instrumentRepository
                .findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase(symbol, exchange)
                .orElseThrow(() -> new TradeXException("Instrument not found", HttpStatus.NOT_FOUND));
        List<OhlcvCandle> candles = candleRepository.findByInstrumentIdAndTimeframeOrderByOpenTimeAsc(inst.getId(), "1D");
        if (candles.size() < 20) {
            throw new TradeXException("Insufficient historical candles for simulation", HttpStatus.BAD_REQUEST);
        }

        UUID id = UUID.randomUUID();
        SimSession s = new SimSession(id, userId, inst.getSymbol(), inst.getExchangeCode(), capital, 20, candles);
        sessions.put(id, s);
        return ApiResponse.ok("Historical simulation created", s.toView());
    }

    @GetMapping("/sessions/{id}")
    public ApiResponse<Map<String, Object>> getSession(@PathVariable UUID id) {
        return ApiResponse.ok(requireOwned(id).toView());
    }

    @PostMapping("/sessions/{id}/step")
    public ApiResponse<Map<String, Object>> step(@PathVariable UUID id, @RequestBody(required = false) Map<String, Object> body) {
        SimSession s = requireOwned(id);
        int delta = body != null && body.containsKey("delta") ? Integer.parseInt(body.get("delta").toString()) : 1;
        s.barIndex = Math.max(10, Math.min(s.candles.size() - 1, s.barIndex + delta));
        return ApiResponse.ok(s.toView());
    }

    @PostMapping("/sessions/{id}/orders")
    public ApiResponse<Map<String, Object>> placeSimOrder(@PathVariable UUID id, @RequestBody Map<String, Object> body) {
        SimSession s = requireOwned(id);
        String side = body.getOrDefault("side", "BUY").toString().toUpperCase();
        BigDecimal qty = new BigDecimal(body.getOrDefault("quantity", "1").toString());
        if (qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new TradeXException("Quantity must be positive", HttpStatus.BAD_REQUEST);
        }
        OhlcvCandle currentBar = s.candles.get(s.barIndex);
        BigDecimal price = currentBar.getClosePrice();
        BigDecimal value = price.multiply(qty).setScale(4, RoundingMode.HALF_UP);

        if ("BUY".equals(side)) {
            if (s.cash.compareTo(value) < 0) {
                throw new TradeXException("Insufficient simulation cash", HttpStatus.BAD_REQUEST);
            }
            BigDecimal newQty = s.qty.add(qty);
            BigDecimal totalCost = s.avgPrice.multiply(s.qty).add(value);
            s.avgPrice = totalCost.divide(newQty, 6, RoundingMode.HALF_UP);
            s.qty = newQty;
            s.cash = s.cash.subtract(value);
            s.orders.add(Map.of("barIndex", s.barIndex, "side", "BUY", "quantity", qty, "price", price, "time", Instant.now().toString()));
        } else if ("SELL".equals(side)) {
            if (s.qty.compareTo(qty) < 0) {
                throw new TradeXException("Insufficient simulation position", HttpStatus.BAD_REQUEST);
            }
            BigDecimal pnl = price.subtract(s.avgPrice).multiply(qty).setScale(4, RoundingMode.HALF_UP);
            s.realizedPnl = s.realizedPnl.add(pnl);
            s.qty = s.qty.subtract(qty);
            if (s.qty.compareTo(BigDecimal.ZERO) == 0) s.avgPrice = BigDecimal.ZERO;
            s.cash = s.cash.add(value);
            s.orders.add(Map.of("barIndex", s.barIndex, "side", "SELL", "quantity", qty, "price", price, "pnl", pnl, "time", Instant.now().toString()));
        } else {
            throw new TradeXException("Order side must be BUY or SELL", HttpStatus.BAD_REQUEST);
        }
        return ApiResponse.ok("Simulation order filled at bar close", s.toView());
    }

    private SimSession requireOwned(UUID id) {
        SimSession s = sessions.get(id);
        if (s == null || !s.userId.equals(SecurityUtils.currentUserId())) {
            throw new TradeXException("Simulation session not found", HttpStatus.NOT_FOUND);
        }
        return s;
    }

    private static class SimSession {
        final UUID id;
        final UUID userId;
        final String symbol;
        final String exchangeCode;
        final BigDecimal startingCapital;
        final List<OhlcvCandle> candles;
        BigDecimal cash;
        BigDecimal qty = BigDecimal.ZERO;
        BigDecimal avgPrice = BigDecimal.ZERO;
        BigDecimal realizedPnl = BigDecimal.ZERO;
        int barIndex;
        final List<Map<String, Object>> orders = new ArrayList<>();

        SimSession(UUID id, UUID userId, String symbol, String exchangeCode, BigDecimal startingCapital, int barIndex, List<OhlcvCandle> candles) {
            this.id = id;
            this.userId = userId;
            this.symbol = symbol;
            this.exchangeCode = exchangeCode;
            this.startingCapital = startingCapital;
            this.cash = startingCapital;
            this.barIndex = Math.min(barIndex, candles.size() - 1);
            this.candles = candles;
        }

        Map<String, Object> toView() {
            // Strictly slice up to barIndex to prevent look-ahead bias
            List<Map<String, Object>> visible = candles.subList(0, barIndex + 1).stream()
                    .map(c -> Map.<String, Object>of(
                            "time", c.getOpenTime().getEpochSecond(),
                            "open", c.getOpenPrice(),
                            "high", c.getHighPrice(),
                            "low", c.getLowPrice(),
                            "close", c.getClosePrice()
                    )).toList();
            BigDecimal currentPrice = candles.get(barIndex).getClosePrice();
            BigDecimal equity = cash.add(qty.multiply(currentPrice)).setScale(4, RoundingMode.HALF_UP);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("id", id);
            out.put("symbol", symbol);
            out.put("exchangeCode", exchangeCode);
            out.put("mode", "HISTORICAL_REPLAY");
            out.put("startingCapital", startingCapital);
            out.put("cashBalance", cash);
            out.put("positionQty", qty);
            out.put("avgEntryPrice", avgPrice);
            out.put("currentPrice", currentPrice);
            out.put("totalEquity", equity);
            out.put("realizedPnl", realizedPnl);
            out.put("barIndex", barIndex);
            out.put("totalBars", candles.size());
            out.put("visibleCandles", visible);
            out.put("orders", orders);
            return out;
        }
    }
}
