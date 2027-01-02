package com.tradex.market.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.tradex.common.exception.TradeXException;
import com.tradex.execution.dto.MarketDepthResponse;
import com.tradex.execution.service.MarketDepthService;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.market.dto.MarketOverviewDto;
import com.tradex.market.dto.MarketOverviewDto.CandlePointDto;
import com.tradex.market.dto.MarketOverviewDto.InstrumentDetailDto;
import com.tradex.market.dto.MarketOverviewDto.MarketMoverItemDto;
import com.tradex.market.dto.MarketOverviewDto.MarketMoversDto;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.entity.OhlcvCandle;
import com.tradex.market.repository.MarketQuoteRepository;
import com.tradex.market.repository.OhlcvCandleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * TradeX v1.3.0 Phase 2 — Market Intelligence Service.
 * Reuses Phase 1 MarketDataCacheService (fail-open), MarketDataProviderRegistry,
 * MarketSessionService, and MarketDepthService.
 * Uses batch quote lookup to avoid N+1 queries.
 */
@Service
public class MarketIntelligenceService {

    private static final String DISCLAIMER =
            "Crypto spot quotes use Coinbase public API (LIVE). NSE/BSE/NYSE/NASDAQ intraday equities and indices are SIMULATED for paper trading and education only.";

    private static final Set<String> ALLOWED_EXCHANGES = Set.of("ALL", "NSE", "BSE", "NASDAQ", "NYSE", "CRYPTO");
    private static final Set<String> ALLOWED_CATEGORIES = Set.of("ALL", "EQUITY", "CRYPTO", "INDEX");

    private final InstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;
    private final OhlcvCandleRepository candleRepository;
    private final MarketSessionService sessionService;
    private final MarketDepthService marketDepthService;
    private final MarketDataProviderRegistry providerRegistry;
    private final MarketDataCacheService cacheService;

    public MarketIntelligenceService(
            InstrumentRepository instrumentRepository,
            MarketQuoteRepository quoteRepository,
            OhlcvCandleRepository candleRepository,
            MarketSessionService sessionService,
            MarketDepthService marketDepthService,
            MarketDataProviderRegistry providerRegistry,
            MarketDataCacheService cacheService) {
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
        this.candleRepository = candleRepository;
        this.sessionService = sessionService;
        this.marketDepthService = marketDepthService;
        this.providerRegistry = providerRegistry;
        this.cacheService = cacheService;
    }

    @Transactional(readOnly = true)
    public MarketOverviewDto getOverview() {
        String key = cacheService.namespaceKey("overview", "registry", "all", "all", "summary");
        return cacheService.getOrLoad(
                key,
                new TypeReference<MarketOverviewDto>() {},
                cacheService.getIndexTtl(),
                this::buildOverview
        );
    }

    private MarketOverviewDto buildOverview() {
        List<Instrument> instruments = instrumentRepository.findAll();
        Map<UUID, MarketQuote> quoteMap = quoteRepository.findAll().stream()
                .collect(Collectors.toMap(MarketQuote::getInstrumentId, Function.identity(), (a, b) -> a));

        List<MarketMoverItemDto> indianIndices = new ArrayList<>();
        List<MarketMoverItemDto> usIndices = new ArrayList<>();
        List<MarketMoverItemDto> cryptoSummary = new ArrayList<>();

        for (Instrument inst : instruments) {
            MarketQuote q = quoteMap.get(inst.getId());
            MarketMoverItemDto dto = toItem(inst, q);
            if (inst.isIndex()) {
                if ("NSE".equalsIgnoreCase(inst.getExchangeCode()) || "BSE".equalsIgnoreCase(inst.getExchangeCode())) {
                    indianIndices.add(dto);
                } else {
                    usIndices.add(dto);
                }
            } else if ("CRYPTO".equalsIgnoreCase(inst.getExchangeCode())) {
                cryptoSummary.add(dto);
            }
        }

        indianIndices.sort(Comparator.comparing(MarketMoverItemDto::symbol));
        usIndices.sort(Comparator.comparing(MarketMoverItemDto::symbol));
        cryptoSummary.sort(Comparator.comparing(MarketMoverItemDto::symbol));

        Map<String, Object> sessions = new LinkedHashMap<>();
        sessionService.getAllStatuses().forEach(sessions::put);

        MarketMoversDto movers = computeMovers(instruments, quoteMap, "ALL", "ALL", 5);
        return new MarketOverviewDto(indianIndices, usIndices, cryptoSummary, sessions, movers, Instant.now(), DISCLAIMER);
    }

    @Transactional(readOnly = true)
    public MarketMoversDto getMovers(String exchange, String category, int limit) {
        String ex = normalizeFilter(exchange, ALLOWED_EXCHANGES, "exchange");
        String cat = normalizeFilter(category, ALLOWED_CATEGORIES, "category");
        int safeLimit = Math.max(1, Math.min(limit, 25));

        String key = cacheService.namespaceKey("movers", "registry", cat, ex, "limit_" + safeLimit);
        return cacheService.getOrLoad(
                key,
                new TypeReference<MarketMoversDto>() {},
                cacheService.getQuoteTtl(),
                () -> {
                    List<Instrument> instruments = instrumentRepository.findAll();
                    Map<UUID, MarketQuote> quoteMap = quoteRepository.findAll().stream()
                            .collect(Collectors.toMap(MarketQuote::getInstrumentId, Function.identity(), (a, b) -> a));
                    return computeMovers(instruments, quoteMap, ex, cat, safeLimit);
                }
        );
    }

    private MarketMoversDto computeMovers(
            List<Instrument> instruments,
            Map<UUID, MarketQuote> quoteMap,
            String exchangeFilter,
            String categoryFilter,
            int limit) {

        List<MarketMoverItemDto> eligible = new ArrayList<>();
        for (Instrument inst : instruments) {
            if (inst.isIndex() && !"INDEX".equals(categoryFilter)) continue;
            if (!"ALL".equals(exchangeFilter) && !exchangeFilter.equalsIgnoreCase(inst.getExchangeCode())) continue;
            if (!"ALL".equals(categoryFilter) && !categoryFilter.equalsIgnoreCase(inst.getAssetClassCode())) continue;
            MarketQuote q = quoteMap.get(inst.getId());
            if (q == null || q.getLastPrice() == null) continue;
            eligible.add(toItem(inst, q));
        }

        if (eligible.isEmpty()) {
            return new MarketMoversDto(exchangeFilter, categoryFilter, "INSUFFICIENT_DATA", 0,
                    List.of(), List.of(), List.of(), List.of(), Instant.now());
        }

        Comparator<MarketMoverItemDto> tieBreaker = Comparator
                .comparing(MarketMoverItemDto::symbol, Comparator.nullsLast(String::compareTo))
                .thenComparing(MarketMoverItemDto::exchangeCode, Comparator.nullsLast(String::compareTo));

        List<MarketMoverItemDto> topGainers = eligible.stream()
                .filter(i -> i.changePercent() != null && i.changePercent().compareTo(BigDecimal.ZERO) > 0)
                .sorted(Comparator.comparing(MarketMoverItemDto::changePercent).reversed().thenComparing(tieBreaker))
                .limit(limit)
                .toList();

        List<MarketMoverItemDto> topLosers = eligible.stream()
                .filter(i -> i.changePercent() != null && i.changePercent().compareTo(BigDecimal.ZERO) < 0)
                .sorted(Comparator.comparing(MarketMoverItemDto::changePercent).thenComparing(tieBreaker))
                .limit(limit)
                .toList();

        List<MarketMoverItemDto> volumeLeaders = eligible.stream()
                .filter(i -> i.volume() != null && i.volume().compareTo(BigDecimal.ZERO) > 0)
                .sorted(Comparator.comparing(MarketMoverItemDto::volume).reversed().thenComparing(tieBreaker))
                .limit(limit)
                .toList();

        List<MarketMoverItemDto> highestMovement = eligible.stream()
                .filter(i -> i.changePercent() != null)
                .sorted(Comparator.comparing((MarketMoverItemDto i) -> i.changePercent().abs()).reversed().thenComparing(tieBreaker))
                .limit(limit)
                .toList();

        return new MarketMoversDto(
                exchangeFilter, categoryFilter, "OK", eligible.size(),
                topGainers, topLosers, volumeLeaders, highestMovement, Instant.now()
        );
    }

    @Transactional
    public InstrumentDetailDto getInstrumentDetail(String exchange, String symbol) {
        if (exchange == null || exchange.isBlank() || symbol == null || symbol.isBlank()) {
            throw new TradeXException("Exchange and symbol are required", HttpStatus.BAD_REQUEST);
        }
        String ex = exchange.trim().toUpperCase();
        String sym = symbol.trim().toUpperCase();

        Instrument inst = instrumentRepository.findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase(sym, ex)
                .orElseThrow(() -> new TradeXException(
                        "Instrument not found: " + sym + " (" + ex + ")",
                        HttpStatus.NOT_FOUND, "INSTRUMENT_NOT_FOUND"));

        MarketQuote quote = quoteRepository.findByInstrumentId(inst.getId()).orElse(null);
        List<OhlcvCandle> candles = candleRepository.findByInstrumentIdAndTimeframeOrderByOpenTimeAsc(inst.getId(), "1D");
        var session = sessionService.getStatus(inst.getExchangeCode());

        String providerCode = providerRegistry.findSupporting(inst.getExchangeCode(), inst.getSymbol())
                .stream()
                .findFirst()
                .map(p -> p.getProviderName())
                .orElse(quote != null ? quote.getSource() : "UNAVAILABLE");

        Map<String, Object> depthSummary = null;
        if (!inst.isIndex() && quote != null) {
            try {
                MarketDepthResponse d = marketDepthService.getDepth(inst.getSymbol(), inst.getExchangeCode(), "NORMAL");
                depthSummary = Map.of(
                        "source", d.source(),
                        "liquidityTier", d.liquidityTier(),
                        "bestBid", d.bestBid(),
                        "bestAsk", d.bestAsk(),
                        "spread", d.spread(),
                        "spreadBps", d.spreadBps()
                );
            } catch (Exception ignored) {
                depthSummary = null;
            }
        }

        Map<String, Object> performance = computeHistoricalPerformance(candles);
        String candleSource = candles.isEmpty() ? "UNAVAILABLE" : candles.get(0).getSource();
        List<CandlePointDto> candleDtos = candles.stream()
                .map(c -> new CandlePointDto(
                        c.getOpenTime().getEpochSecond(),
                        c.getOpenPrice(), c.getHighPrice(), c.getLowPrice(), c.getClosePrice(), c.getVolume()))
                .toList();

        return new InstrumentDetailDto(
                inst.getSymbol(),
                inst.getDisplayName(),
                inst.getExchangeCode(),
                inst.getAssetClassCode(),
                inst.getCurrency(),
                inst.getSector(),
                inst.getIndustry(),
                inst.isIndex(),
                inst.isTradable(),
                quote != null ? quote.getLastPrice() : null,
                quote != null ? quote.getPreviousClose() : inst.getPreviousClose(),
                quote != null ? quote.getDayOpen() : null,
                quote != null ? quote.getDayHigh() : null,
                quote != null ? quote.getDayLow() : null,
                quote != null ? quote.getChangeAmount() : null,
                quote != null ? quote.getChangePercent() : null,
                quote != null ? quote.getVolume() : null,
                quote != null ? quote.getFreshness() : "UNAVAILABLE",
                quote != null ? quote.getSource() : "UNAVAILABLE",
                providerCode,
                quote != null ? quote.getQuoteTimestamp() : null,
                session.status(),
                session.tradingAllowed(),
                depthSummary,
                performance,
                "UNAVAILABLE",
                candleSource,
                candleDtos
        );
    }

    private Map<String, Object> computeHistoricalPerformance(List<OhlcvCandle> candles) {
        Map<String, Object> perf = new LinkedHashMap<>();
        if (candles.size() < 2) {
            perf.put("status", "INSUFFICIENT_DATA");
            perf.put("barsAvailable", candles.size());
            return perf;
        }
        perf.put("status", "OK");
        perf.put("barsAvailable", candles.size());
        BigDecimal latestClose = candles.get(candles.size() - 1).getClosePrice();
        perf.put("return5dPct", periodReturnPct(candles, 5, latestClose));
        perf.put("return30dPct", periodReturnPct(candles, 30, latestClose));
        perf.put("return90dPct", periodReturnPct(candles, 90, latestClose));
        BigDecimal high = candles.stream().map(OhlcvCandle::getHighPrice).max(BigDecimal::compareTo).orElse(null);
        BigDecimal low = candles.stream().map(OhlcvCandle::getLowPrice).min(BigDecimal::compareTo).orElse(null);
        perf.put("periodHigh", high);
        perf.put("periodLow", low);
        return perf;
    }

    private BigDecimal periodReturnPct(List<OhlcvCandle> candles, int daysAgo, BigDecimal latestClose) {
        if (candles.size() <= daysAgo || latestClose == null) return null;
        BigDecimal base = candles.get(candles.size() - 1 - daysAgo).getClosePrice();
        if (base == null || base.compareTo(BigDecimal.ZERO) <= 0) return null;
        return latestClose.subtract(base)
                .multiply(new BigDecimal("100"))
                .divide(base, 2, RoundingMode.HALF_UP);
    }

    private MarketMoverItemDto toItem(Instrument inst, MarketQuote q) {
        return new MarketMoverItemDto(
                inst.getSymbol(),
                inst.getDisplayName(),
                inst.getExchangeCode(),
                inst.getAssetClassCode(),
                inst.getCurrency(),
                inst.getSector(),
                q != null ? q.getLastPrice() : null,
                q != null ? q.getPreviousClose() : inst.getPreviousClose(),
                q != null ? q.getChangeAmount() : null,
                q != null ? q.getChangePercent() : null,
                q != null ? q.getVolume() : null,
                q != null ? q.getFreshness() : "UNAVAILABLE",
                q != null ? q.getSource() : "UNAVAILABLE",
                q != null ? q.getQuoteTimestamp() : null
        );
    }

    private String normalizeFilter(String raw, Set<String> allowed, String field) {
        if (raw == null || raw.isBlank()) return "ALL";
        String val = raw.trim().toUpperCase();
        if (!allowed.contains(val)) {
            throw new TradeXException("Invalid " + field + " filter: " + raw, HttpStatus.BAD_REQUEST, "INVALID_FILTER");
        }
        return val;
    }
}
