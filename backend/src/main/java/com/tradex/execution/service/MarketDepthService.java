package com.tradex.execution.service;

import com.tradex.common.exception.TradeXException;
import com.tradex.execution.dto.MarketDepthResponse;
import com.tradex.execution.engine.MarketImpactModel;
import com.tradex.execution.entity.ExecutionScenario;
import com.tradex.execution.entity.OrderBookLevel;
import com.tradex.execution.entity.SimulatedOrderBook;
import com.tradex.execution.repository.ExecutionScenarioRepository;
import com.tradex.execution.repository.OrderBookLevelRepository;
import com.tradex.execution.repository.SimulatedOrderBookRepository;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.repository.MarketQuoteRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.zip.CRC32;

/**
 * Deterministic 5-level synthetic Level 2 order book generator and reader.
 * - M-1: Controlled deterministic replenishment (depleted books replenish only after
 *        depth-replenish-seconds elapses or when referencePrice moves — never on every API call).
 * - M-2: DB-enforced UNIQUE(instrument_id, snapshot_seq) with bounded retry on concurrent creation.
 * - M-3: Strictly scenario-scoped active snapshot lookup and history filtering.
 * - L-2: Uses explicit TransactionTemplate (REQUIRES_NEW) instead of @Transactional self-invocation.
 * Every snapshot is explicitly labeled source = "SIMULATED_DEPTH".
 */
@Service
public class MarketDepthService {

    public static final String SOURCE_SIMULATED_DEPTH = SimulatedOrderBook.SOURCE_SIMULATED_DEPTH;
    public static final int DEPTH_LEVELS = 5;
    public static final String DEFAULT_SCENARIO = "NORMAL";
    private static final int MAX_SEQ_RETRIES = 3;
    private static final String DISCLAIMER = "Synthetic 5-level order book for paper-trading simulation only. Not real exchange market depth.";

    private static final Set<String> HIGH_LIQUIDITY_SYMBOLS = Set.of(
            "RELIANCE", "TCS", "INFY", "HDFCBANK", "ICICIBANK", "SBIN", "BHARTIARTL", "ITC",
            "AAPL", "MSFT", "NVDA", "GOOGL", "AMZN", "META", "TSLA", "SPY", "QQQ",
            "BTC", "BTC-USD", "ETH", "ETH-USD"
    );

    private static final Set<String> MEDIUM_LIQUIDITY_SYMBOLS = Set.of(
            "WIPRO", "AXISBANK", "KOTAKBANK", "LT", "TATAMOTORS", "MARUTI", "SUNPHARMA",
            "AMD", "NFLX", "JPM", "V", "SOL", "SOL-USD", "BNB", "XRP"
    );

    private final InstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;
    private final SimulatedOrderBookRepository orderBookRepository;
    private final OrderBookLevelRepository levelRepository;
    private final ExecutionScenarioRepository scenarioRepository;
    private final MarketImpactModel impactModel;
    private final TransactionTemplate requiresNewTx;
    private final Duration replenishInterval;

    public MarketDepthService(
            InstrumentRepository instrumentRepository,
            MarketQuoteRepository quoteRepository,
            SimulatedOrderBookRepository orderBookRepository,
            OrderBookLevelRepository levelRepository,
            ExecutionScenarioRepository scenarioRepository,
            MarketImpactModel impactModel,
            PlatformTransactionManager transactionManager,
            @Value("${tradex.execution.depth-replenish-seconds:30}") long replenishSeconds) {
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
        this.orderBookRepository = orderBookRepository;
        this.levelRepository = levelRepository;
        this.scenarioRepository = scenarioRepository;
        this.impactModel = impactModel;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.replenishInterval = Duration.ofSeconds(Math.max(1L, replenishSeconds));
    }

    public ExecutionScenario resolveScenario(String scenarioCode) {
        String code = (scenarioCode == null || scenarioCode.isBlank()) ? DEFAULT_SCENARIO : scenarioCode.trim().toUpperCase();
        Optional<ExecutionScenario> found = scenarioRepository.findByCodeIgnoreCase(code);
        if (found.isPresent()) {
            return found.get();
        }
        // In test profiles (H2 without Flyway seed), lazily seed the standard 4 scenarios in an explicit tx.
        if (scenarioRepository.count() == 0) {
            seedDefaultScenariosInTx();
            return scenarioRepository.findByCodeIgnoreCase(code)
                    .orElseThrow(() -> new TradeXException("Unknown execution scenario: " + code, HttpStatus.BAD_REQUEST, "INVALID_SCENARIO"));
        }
        throw new TradeXException("Unknown execution scenario: " + code, HttpStatus.BAD_REQUEST, "INVALID_SCENARIO");
    }

    public List<ExecutionScenario> listActiveScenarios() {
        List<ExecutionScenario> list = scenarioRepository.findByActiveTrueOrderByCodeAsc();
        if (list.isEmpty()) {
            seedDefaultScenariosInTx();
            list = scenarioRepository.findByActiveTrueOrderByCodeAsc();
        }
        return list;
    }

    private void seedDefaultScenariosInTx() {
        requiresNewTx.executeWithoutResult(status -> {
            if (scenarioRepository.count() > 0) return;
            List<ExecutionScenario> defaults = List.of(
                    buildScenario("NORMAL", "Normal Liquidity", "Standard synthetic 5-level depth with moderate bid-ask spread and square-root market impact.",
                            "1.0000", "0.000500", "1.0000", "1.0000", "150.0000"),
                    buildScenario("VOLATILE", "High Volatility", "Wider synthetic spreads and elevated volatility multiplier for stress-testing orders.",
                            "2.2500", "0.001200", "0.7000", "2.0000", "300.0000"),
                    buildScenario("THIN_LIQUIDITY", "Thin Liquidity", "Shallow synthetic book depth to demonstrate partial fills and market-order liquidity exhaustion.",
                            "3.0000", "0.001800", "0.2500", "1.5000", "400.0000"),
                    buildScenario("ZERO_SLIPPAGE", "Educational Zero-Slippage", "Zero impact adjustment for baseline educational comparisons; spread still shown transparently.",
                            "0.5000", "0.000000", "2.0000", "0.0000", "0.0000")
            );
            scenarioRepository.saveAllAndFlush(defaults);
        });
    }

    private ExecutionScenario buildScenario(String code, String name, String desc,
                                            String spreadMult, String k, String depthMult,
                                            String volMult, String maxImpact) {
        ExecutionScenario s = new ExecutionScenario();
        s.setCode(code);
        s.setName(name);
        s.setDescription(desc);
        s.setSpreadMultiplier(new BigDecimal(spreadMult));
        s.setImpactCoefficientK(new BigDecimal(k));
        s.setDepthQtyMultiplier(new BigDecimal(depthMult));
        s.setVolatilityMultiplier(new BigDecimal(volMult));
        s.setMaxImpactBps(new BigDecimal(maxImpact));
        s.setActive(true);
        return s;
    }

    @Transactional
    public SimulatedOrderBook getOrCreateActiveBook(Instrument instrument, MarketQuote quote, String scenarioCode) {
        ExecutionScenario scenario = resolveScenario(scenarioCode);
        BigDecimal ref = quote.getLastPrice().setScale(6, RoundingMode.HALF_UP);

        // M-3: Strictly scope lookup to (instrumentId, scenarioCode)
        Optional<SimulatedOrderBook> existingOpt = orderBookRepository
                .findFirstByInstrumentIdAndScenarioCodeIgnoreCaseOrderBySnapshotSeqDesc(instrument.getId(), scenario.getCode());

        if (existingOpt.isPresent()) {
            SimulatedOrderBook existing = existingOpt.get();
            if (existing.getReferencePrice().compareTo(ref) == 0) {
                // M-1: Preserve consumed liquidity during cooldown; replenish ONLY if fully depleted AND interval elapsed
                if (isFullyDepleted(existing.getId())) {
                    Instant nextReplenishAt = existing.getSnapshotTime().plus(replenishInterval);
                    if (Instant.now().isBefore(nextReplenishAt)) {
                        return existing;
                    }
                    // Interval elapsed on depleted book -> fall through to generate deterministic replenished snapshot
                } else {
                    return existing;
                }
            }
        }
        return generateSnapshot(instrument, quote, scenario);
    }

    @Transactional
    public SimulatedOrderBook generateSnapshot(Instrument instrument, MarketQuote quote, ExecutionScenario scenario) {
        for (int attempt = 1; attempt <= MAX_SEQ_RETRIES; attempt++) {
            try {
                return createSnapshotOnce(instrument, quote, scenario);
            } catch (DataIntegrityViolationException ex) {
                if (attempt == MAX_SEQ_RETRIES) {
                    throw ex;
                }
            }
        }
        throw new TradeXException("Unable to allocate unique order book snapshot sequence", HttpStatus.CONFLICT, "SNAPSHOT_SEQ_CONFLICT");
    }

    private SimulatedOrderBook createSnapshotOnce(Instrument instrument, MarketQuote quote, ExecutionScenario scenario) {
        String tier = classifyLiquidityTier(instrument);
        BigDecimal refPrice = quote.getLastPrice().setScale(6, RoundingMode.HALF_UP);
        BigDecimal tick = (instrument.getTickSize() != null && instrument.getTickSize().compareTo(BigDecimal.ZERO) > 0)
                ? instrument.getTickSize()
                : defaultTick(refPrice);

        long nextSeq = orderBookRepository.findFirstByInstrumentIdOrderBySnapshotSeqDesc(instrument.getId())
                .map(b -> b.getSnapshotSeq() + 1L)
                .orElse(1L);

        // Deterministic seed per (instrumentId, refPrice, scenarioCode)
        long seed = computeDeterministicSeed(instrument.getId(), refPrice, scenario.getCode());
        Random rng = new Random(seed);

        BigDecimal baseSpreadBps = switch (tier) {
            case "HIGH" -> new BigDecimal("4");
            case "MEDIUM" -> new BigDecimal("10");
            default -> new BigDecimal("22");
        };
        BigDecimal effectiveSpreadBps = baseSpreadBps.multiply(scenario.getSpreadMultiplier()).max(new BigDecimal("1"));
        BigDecimal halfSpread = refPrice.multiply(effectiveSpreadBps)
                .divide(new BigDecimal("20000"), 6, RoundingMode.HALF_UP);
        halfSpread = roundUpToTick(halfSpread.max(tick), tick);

        BigDecimal step = refPrice.multiply(new BigDecimal("0.0005"))
                .multiply(scenario.getSpreadMultiplier())
                .max(tick);
        step = roundUpToTick(step, tick);

        BigDecimal bestBid = refPrice.subtract(halfSpread).max(tick).setScale(6, RoundingMode.HALF_UP);
        BigDecimal bestAsk = refPrice.add(halfSpread).setScale(6, RoundingMode.HALF_UP);
        if (bestAsk.compareTo(bestBid) <= 0) {
            bestAsk = bestBid.add(tick).setScale(6, RoundingMode.HALF_UP);
        }

        BigDecimal spreadBps = impactModel.computeSpreadBps(bestBid, bestAsk, refPrice);

        SimulatedOrderBook book = new SimulatedOrderBook();
        book.setInstrumentId(instrument.getId());
        book.setSymbol(instrument.getSymbol());
        book.setExchangeCode(instrument.getExchangeCode());
        book.setSnapshotSeq(nextSeq);
        book.setReferencePrice(refPrice);
        book.setBestBid(bestBid);
        book.setBestAsk(bestAsk);
        book.setSpreadBps(spreadBps);
        book.setLiquidityTier(tier);
        book.setScenarioCode(scenario.getCode());
        book.setSource(SOURCE_SIMULATED_DEPTH);
        book.setSnapshotTime(Instant.now());
        book = orderBookRepository.saveAndFlush(book);

        BigDecimal baseQty = baseLevelQuantity(instrument, tier).multiply(scenario.getDepthQtyMultiplier());
        List<OrderBookLevel> levels = new ArrayList<>(DEPTH_LEVELS * 2);

        for (int i = 1; i <= DEPTH_LEVELS; i++) {
            BigDecimal bidPrice = bestBid.subtract(step.multiply(BigDecimal.valueOf(i - 1))).max(tick).setScale(6, RoundingMode.HALF_UP);
            BigDecimal askPrice = bestAsk.add(step.multiply(BigDecimal.valueOf(i - 1))).setScale(6, RoundingMode.HALF_UP);

            BigDecimal bidQty = scaleDeterministicQty(instrument, baseQty, i, rng);
            BigDecimal askQty = scaleDeterministicQty(instrument, baseQty, i, rng);

            OrderBookLevel bid = new OrderBookLevel();
            bid.setOrderBookId(book.getId());
            bid.setSide("BID");
            bid.setLevelIndex(i);
            bid.setPrice(bidPrice);
            bid.setQuantity(bidQty);
            bid.setRemainingQuantity(bidQty);
            bid.setOrderCount(2 + i + rng.nextInt(4));
            levels.add(bid);

            OrderBookLevel ask = new OrderBookLevel();
            ask.setOrderBookId(book.getId());
            ask.setSide("ASK");
            ask.setLevelIndex(i);
            ask.setPrice(askPrice);
            ask.setQuantity(askQty);
            ask.setRemainingQuantity(askQty);
            ask.setOrderCount(2 + i + rng.nextInt(4));
            levels.add(ask);
        }
        levelRepository.saveAll(levels);
        return book;
    }

    private boolean isFullyDepleted(UUID bookId) {
        List<OrderBookLevel> levels = levelRepository.findByOrderBookIdOrderBySideAscLevelIndexAsc(bookId);
        if (levels.isEmpty()) return true;
        boolean askEmpty = true;
        boolean bidEmpty = true;
        for (OrderBookLevel l : levels) {
            if (l.getRemainingQuantity().compareTo(BigDecimal.ZERO) > 0) {
                if ("ASK".equals(l.getSide())) askEmpty = false;
                if ("BID".equals(l.getSide())) bidEmpty = false;
            }
        }
        return askEmpty || bidEmpty;
    }

    @Transactional
    public MarketDepthResponse getDepth(String symbol, String exchange, String scenarioCode) {
        Instrument inst = (exchange != null && !exchange.isBlank()
                ? instrumentRepository.findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase(symbol, exchange)
                : instrumentRepository.findFirstBySymbolIgnoreCase(symbol))
                .orElseThrow(() -> new TradeXException("Instrument not found: " + symbol, HttpStatus.NOT_FOUND, "DEPTH_UNAVAILABLE"));

        MarketQuote quote = quoteRepository.findByInstrumentId(inst.getId())
                .orElseThrow(() -> new TradeXException("Market quote unavailable for: " + symbol, HttpStatus.NOT_FOUND, "DEPTH_UNAVAILABLE"));

        SimulatedOrderBook book = getOrCreateActiveBook(inst, quote, scenarioCode);
        return toResponse(book);
    }

    @Transactional(readOnly = true)
    public List<MarketDepthResponse> getDepthHistory(String symbol, String exchange, int limit) {
        return getDepthHistory(symbol, exchange, null, limit);
    }

    @Transactional(readOnly = true)
    public List<MarketDepthResponse> getDepthHistory(String symbol, String exchange, String scenarioCode, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        String ex = (exchange != null && !exchange.isBlank()) ? exchange : resolveExchange(symbol);
        List<SimulatedOrderBook> books;
        if (scenarioCode != null && !scenarioCode.isBlank()) {
            ExecutionScenario scenario = resolveScenario(scenarioCode);
            books = orderBookRepository
                    .findBySymbolIgnoreCaseAndExchangeCodeIgnoreCaseAndScenarioCodeIgnoreCaseOrderBySnapshotSeqDesc(
                            symbol, ex, scenario.getCode(), PageRequest.of(0, safeLimit));
        } else {
            books = orderBookRepository
                    .findBySymbolIgnoreCaseAndExchangeCodeIgnoreCaseOrderBySnapshotSeqDesc(
                            symbol, ex, PageRequest.of(0, safeLimit));
        }
        return books.stream().map(this::toResponse).toList();
    }

    public MarketDepthResponse toResponse(SimulatedOrderBook book) {
        List<OrderBookLevel> allLevels = levelRepository.findByOrderBookIdOrderBySideAscLevelIndexAsc(book.getId());
        List<MarketDepthResponse.DepthLevelDto> bids = new ArrayList<>();
        List<MarketDepthResponse.DepthLevelDto> asks = new ArrayList<>();
        for (OrderBookLevel l : allLevels) {
            var dto = new MarketDepthResponse.DepthLevelDto(
                    l.getLevelIndex(), l.getPrice(), l.getQuantity(), l.getRemainingQuantity(), l.getOrderCount());
            if ("BID".equals(l.getSide())) {
                bids.add(dto);
            } else {
                asks.add(dto);
            }
        }
        return new MarketDepthResponse(
                book.getId(),
                book.getSymbol(),
                book.getExchangeCode(),
                SOURCE_SIMULATED_DEPTH,
                book.getLiquidityTier(),
                book.getScenarioCode(),
                book.getSnapshotSeq(),
                book.getReferencePrice(),
                book.getBestBid(),
                book.getBestAsk(),
                book.getBestAsk().subtract(book.getBestBid()).setScale(6, RoundingMode.HALF_UP),
                book.getSpreadBps(),
                bids,
                asks,
                book.getSnapshotTime(),
                DISCLAIMER
        );
    }

    public String classifyLiquidityTier(Instrument instrument) {
        String sym = instrument.getSymbol().toUpperCase();
        if (HIGH_LIQUIDITY_SYMBOLS.contains(sym)) return "HIGH";
        if (MEDIUM_LIQUIDITY_SYMBOLS.contains(sym)) return "MEDIUM";
        return "THIN";
    }

    private BigDecimal baseLevelQuantity(Instrument instrument, String tier) {
        if ("CRYPTO".equalsIgnoreCase(instrument.getExchangeCode())) {
            return switch (tier) {
                case "HIGH" -> new BigDecimal("2.50000000");
                case "MEDIUM" -> new BigDecimal("15.00000000");
                default -> new BigDecimal("5.00000000");
            };
        }
        return switch (tier) {
            case "HIGH" -> new BigDecimal("250.00000000");
            case "MEDIUM" -> new BigDecimal("100.00000000");
            default -> new BigDecimal("35.00000000");
        };
    }

    private BigDecimal scaleDeterministicQty(Instrument instrument, BigDecimal baseQty, int levelIndex, Random rng) {
        double depthFactor = 1.0 + (levelIndex - 1) * 0.30;
        double jitter = 0.85 + rng.nextDouble() * 0.30;
        BigDecimal raw = baseQty.multiply(BigDecimal.valueOf(depthFactor * jitter));
        if ("CRYPTO".equalsIgnoreCase(instrument.getExchangeCode())) {
            return raw.max(new BigDecimal("0.01000000")).setScale(8, RoundingMode.HALF_UP);
        }
        return raw.setScale(0, RoundingMode.HALF_UP).max(BigDecimal.ONE).setScale(8, RoundingMode.HALF_UP);
    }

    private BigDecimal defaultTick(BigDecimal refPrice) {
        if (refPrice.compareTo(new BigDecimal("10")) < 0) return new BigDecimal("0.01");
        return new BigDecimal("0.05");
    }

    private BigDecimal roundUpToTick(BigDecimal value, BigDecimal tick) {
        if (tick.compareTo(BigDecimal.ZERO) <= 0) return value.setScale(6, RoundingMode.HALF_UP);
        BigDecimal steps = value.divide(tick, 0, RoundingMode.CEILING);
        return steps.multiply(tick).setScale(6, RoundingMode.HALF_UP);
    }

    private long computeDeterministicSeed(UUID instrumentId, BigDecimal refPrice, String scenarioCode) {
        String key = instrumentId + "|" + refPrice.stripTrailingZeros().toPlainString() + "|" + scenarioCode;
        CRC32 crc = new CRC32();
        crc.update(key.getBytes(StandardCharsets.UTF_8));
        return crc.getValue();
    }

    private String resolveExchange(String symbol) {
        return instrumentRepository.findFirstBySymbolIgnoreCase(symbol)
                .map(Instrument::getExchangeCode)
                .orElse("NSE");
    }
}
