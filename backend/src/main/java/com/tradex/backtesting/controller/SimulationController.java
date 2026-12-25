package com.tradex.backtesting.controller;

import com.tradex.auth.security.SecurityUtils;
import com.tradex.backtesting.entity.SimulationOrder;
import com.tradex.backtesting.entity.SimulationSession;
import com.tradex.backtesting.repository.SimulationOrderRepository;
import com.tradex.backtesting.repository.SimulationSessionRepository;
import com.tradex.common.exception.TradeXException;
import com.tradex.common.response.ApiResponse;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.market.entity.OhlcvCandle;
import com.tradex.market.repository.OhlcvCandleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Persistent Historical Trading Simulation (Bar-by-Bar Replay) Controller.
 * Stores sessions and orders in PostgreSQL and strictly prevents look-ahead bias
 * by only returning candles up to currentBarIndex.
 */
@RestController
@RequestMapping("/api/v1/simulation")
public class SimulationController {

    private final InstrumentRepository instrumentRepository;
    private final OhlcvCandleRepository candleRepository;
    private final SimulationSessionRepository sessionRepository;
    private final SimulationOrderRepository orderRepository;

    public SimulationController(
            InstrumentRepository instrumentRepository,
            OhlcvCandleRepository candleRepository,
            SimulationSessionRepository sessionRepository,
            SimulationOrderRepository orderRepository) {
        this.instrumentRepository = instrumentRepository;
        this.candleRepository = candleRepository;
        this.sessionRepository = sessionRepository;
        this.orderRepository = orderRepository;
    }

    @GetMapping("/sessions")
    public ApiResponse<List<Map<String, Object>>> listSessions() {
        UUID userId = SecurityUtils.currentUserId();
        List<SimulationSession> list = sessionRepository.findByUserIdOrderByUpdatedAtDesc(userId);
        return ApiResponse.ok(list.stream().map(this::toSummaryView).toList());
    }

    @PostMapping("/sessions")
    @Transactional
    public ApiResponse<Map<String, Object>> createSession(@RequestBody Map<String, Object> body) {
        UUID userId = SecurityUtils.currentUserId();
        String symbol = body.getOrDefault("symbol", "RELIANCE").toString();
        String exchange = body.getOrDefault("exchangeCode", "NSE").toString();
        BigDecimal capital = new BigDecimal(body.getOrDefault("startingCapital", "1000000").toString());
        if (capital.compareTo(BigDecimal.ZERO) <= 0) {
            throw new TradeXException("Starting capital must be positive", HttpStatus.BAD_REQUEST);
        }

        Instrument inst = instrumentRepository
                .findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase(symbol, exchange)
                .orElseThrow(() -> new TradeXException("Instrument not found", HttpStatus.NOT_FOUND));
        List<OhlcvCandle> candles = candleRepository.findByInstrumentIdAndTimeframeOrderByOpenTimeAsc(inst.getId(), "1D");
        if (candles.size() < 20) {
            throw new TradeXException("Insufficient historical candles for simulation", HttpStatus.BAD_REQUEST);
        }

        SimulationSession s = new SimulationSession();
        s.setUserId(userId);
        s.setName(body.getOrDefault("name", inst.getSymbol() + " Historical Replay").toString());
        s.setInstrumentId(inst.getId());
        s.setSymbol(inst.getSymbol());
        s.setTimeframe("1D");
        s.setStartingCapital(capital.setScale(4, RoundingMode.HALF_UP));
        s.setCashBalance(capital.setScale(4, RoundingMode.HALF_UP));
        s.setCurrentBarIndex(Math.min(20, candles.size() - 1));
        s.setStatus("ACTIVE");
        s = sessionRepository.save(s);

        return ApiResponse.ok("Historical simulation created", toDetailView(s, inst.getExchangeCode(), candles));
    }

    @GetMapping("/sessions/{id}")
    public ApiResponse<Map<String, Object>> getSession(@PathVariable UUID id) {
        SimulationSession s = requireOwned(id);
        Instrument inst = instrumentRepository.findById(s.getInstrumentId()).orElse(null);
        List<OhlcvCandle> candles = candleRepository.findByInstrumentIdAndTimeframeOrderByOpenTimeAsc(s.getInstrumentId(), "1D");
        return ApiResponse.ok(toDetailView(s, inst != null ? inst.getExchangeCode() : "UNKNOWN", candles));
    }

    @PostMapping("/sessions/{id}/step")
    @Transactional
    public ApiResponse<Map<String, Object>> step(@PathVariable UUID id, @RequestBody(required = false) Map<String, Object> body) {
        SimulationSession s = requireOwned(id);
        List<OhlcvCandle> candles = candleRepository.findByInstrumentIdAndTimeframeOrderByOpenTimeAsc(s.getInstrumentId(), "1D");
        if (candles.isEmpty()) {
            throw new TradeXException("Historical candles unavailable", HttpStatus.BAD_REQUEST);
        }
        int delta = body != null && body.containsKey("delta") ? Integer.parseInt(body.get("delta").toString()) : 1;
        int nextIndex = Math.max(10, Math.min(candles.size() - 1, s.getCurrentBarIndex() + delta));
        s.setCurrentBarIndex(nextIndex);
        s = sessionRepository.save(s);
        Instrument inst = instrumentRepository.findById(s.getInstrumentId()).orElse(null);
        return ApiResponse.ok(toDetailView(s, inst != null ? inst.getExchangeCode() : "UNKNOWN", candles));
    }

    @PostMapping("/sessions/{id}/orders")
    @Transactional
    public ApiResponse<Map<String, Object>> placeSimOrder(@PathVariable UUID id, @RequestBody Map<String, Object> body) {
        SimulationSession s = requireOwned(id);
        List<OhlcvCandle> candles = candleRepository.findByInstrumentIdAndTimeframeOrderByOpenTimeAsc(s.getInstrumentId(), "1D");
        if (candles.isEmpty()) {
            throw new TradeXException("Historical candles unavailable", HttpStatus.BAD_REQUEST);
        }

        String side = body.getOrDefault("side", "BUY").toString().toUpperCase();
        BigDecimal qty = new BigDecimal(body.getOrDefault("quantity", "1").toString());
        if (qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new TradeXException("Quantity must be positive", HttpStatus.BAD_REQUEST);
        }

        OhlcvCandle currentBar = candles.get(Math.min(s.getCurrentBarIndex(), candles.size() - 1));
        BigDecimal price = currentBar.getClosePrice();
        BigDecimal value = price.multiply(qty).setScale(4, RoundingMode.HALF_UP);

        SimulationOrder order = new SimulationOrder();
        order.setSessionId(s.getId());
        order.setBarIndex(s.getCurrentBarIndex());
        order.setSide(side);
        order.setQuantity(qty.setScale(8, RoundingMode.HALF_UP));
        order.setPrice(price);

        if ("BUY".equals(side)) {
            if (s.getCashBalance().compareTo(value) < 0) {
                throw new TradeXException("Insufficient simulation cash", HttpStatus.BAD_REQUEST);
            }
            BigDecimal newQty = s.getPositionQty().add(qty);
            BigDecimal totalCost = s.getAvgEntryPrice().multiply(s.getPositionQty()).add(value);
            s.setAvgEntryPrice(totalCost.divide(newQty, 6, RoundingMode.HALF_UP));
            s.setPositionQty(newQty.setScale(8, RoundingMode.HALF_UP));
            s.setCashBalance(s.getCashBalance().subtract(value));
            order.setPnl(BigDecimal.ZERO);
        } else if ("SELL".equals(side)) {
            if (s.getPositionQty().compareTo(qty) < 0) {
                throw new TradeXException("Insufficient simulation position", HttpStatus.BAD_REQUEST);
            }
            BigDecimal pnl = price.subtract(s.getAvgEntryPrice()).multiply(qty).setScale(4, RoundingMode.HALF_UP);
            s.setRealizedPnl(s.getRealizedPnl().add(pnl));
            s.setPositionQty(s.getPositionQty().subtract(qty).setScale(8, RoundingMode.HALF_UP));
            if (s.getPositionQty().compareTo(BigDecimal.ZERO) == 0) {
                s.setAvgEntryPrice(BigDecimal.ZERO);
            }
            s.setCashBalance(s.getCashBalance().add(value));
            order.setPnl(pnl);
        } else {
            throw new TradeXException("Order side must be BUY or SELL", HttpStatus.BAD_REQUEST);
        }

        orderRepository.save(order);
        s = sessionRepository.save(s);
        Instrument inst = instrumentRepository.findById(s.getInstrumentId()).orElse(null);
        return ApiResponse.ok("Simulation order filled at bar close", toDetailView(s, inst != null ? inst.getExchangeCode() : "UNKNOWN", candles));
    }

    @DeleteMapping("/sessions/{id}")
    @Transactional
    public ApiResponse<Void> deleteSession(@PathVariable UUID id) {
        SimulationSession s = requireOwned(id);
        sessionRepository.delete(s);
        return ApiResponse.ok("Simulation session deleted", null);
    }

    private SimulationSession requireOwned(UUID id) {
        return sessionRepository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Simulation session not found", HttpStatus.NOT_FOUND));
    }

    private Map<String, Object> toSummaryView(SimulationSession s) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", s.getId());
        out.put("name", s.getName());
        out.put("symbol", s.getSymbol());
        out.put("timeframe", s.getTimeframe());
        out.put("startingCapital", s.getStartingCapital());
        out.put("cashBalance", s.getCashBalance());
        out.put("positionQty", s.getPositionQty());
        out.put("realizedPnl", s.getRealizedPnl());
        out.put("barIndex", s.getCurrentBarIndex());
        out.put("status", s.getStatus());
        out.put("updatedAt", s.getUpdatedAt());
        return out;
    }

    private Map<String, Object> toDetailView(SimulationSession s, String exchangeCode, List<OhlcvCandle> candles) {
        int safeIdx = candles.isEmpty() ? 0 : Math.min(s.getCurrentBarIndex(), candles.size() - 1);
        List<Map<String, Object>> visible = candles.isEmpty() ? List.of() : candles.subList(0, safeIdx + 1).stream()
                .map(c -> Map.<String, Object>of(
                        "time", c.getOpenTime().getEpochSecond(),
                        "open", c.getOpenPrice(),
                        "high", c.getHighPrice(),
                        "low", c.getLowPrice(),
                        "close", c.getClosePrice()
                )).toList();
        BigDecimal currentPrice = candles.isEmpty() ? BigDecimal.ZERO : candles.get(safeIdx).getClosePrice();
        BigDecimal equity = s.getCashBalance().add(s.getPositionQty().multiply(currentPrice)).setScale(4, RoundingMode.HALF_UP);
        List<SimulationOrder> orders = orderRepository.findBySessionIdOrderByCreatedAtAsc(s.getId());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", s.getId());
        out.put("name", s.getName());
        out.put("symbol", s.getSymbol());
        out.put("exchangeCode", exchangeCode);
        out.put("mode", "HISTORICAL_REPLAY");
        out.put("startingCapital", s.getStartingCapital());
        out.put("cashBalance", s.getCashBalance());
        out.put("positionQty", s.getPositionQty());
        out.put("avgEntryPrice", s.getAvgEntryPrice());
        out.put("currentPrice", currentPrice);
        out.put("totalEquity", equity);
        out.put("realizedPnl", s.getRealizedPnl());
        out.put("barIndex", safeIdx);
        out.put("totalBars", candles.size());
        out.put("status", s.getStatus());
        out.put("visibleCandles", visible);
        out.put("orders", orders);
        return out;
    }
}
