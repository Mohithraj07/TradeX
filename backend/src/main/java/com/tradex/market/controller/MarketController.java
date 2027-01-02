package com.tradex.market.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.tradex.chart.service.TechnicalIndicatorService;
import com.tradex.common.exception.TradeXException;
import com.tradex.common.response.ApiResponse;
import com.tradex.execution.dto.MarketDepthResponse;
import com.tradex.execution.entity.ExecutionScenario;
import com.tradex.execution.service.MarketDepthService;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.market.dto.MarketDataProviderDto;
import com.tradex.market.dto.MarketOverviewDto;
import com.tradex.market.dto.MarketOverviewDto.InstrumentDetailDto;
import com.tradex.market.dto.MarketOverviewDto.MarketMoversDto;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.entity.OhlcvCandle;
import com.tradex.market.repository.MarketQuoteRepository;
import com.tradex.market.repository.OhlcvCandleRepository;
import com.tradex.market.service.MarketDataCacheService;
import com.tradex.market.service.MarketDataProviderRegistry;
import com.tradex.market.service.MarketIntelligenceService;
import com.tradex.market.service.MarketSessionService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class MarketController {

    private final MarketSessionService sessionService;
    private final InstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;
    private final OhlcvCandleRepository candleRepository;
    private final TechnicalIndicatorService indicatorService;
    private final MarketDepthService marketDepthService;
    private final MarketDataProviderRegistry providerRegistry;
    private final MarketDataCacheService cacheService;
    private final MarketIntelligenceService intelligenceService;

    public MarketController(
            MarketSessionService sessionService,
            InstrumentRepository instrumentRepository,
            MarketQuoteRepository quoteRepository,
            OhlcvCandleRepository candleRepository,
            TechnicalIndicatorService indicatorService,
            MarketDepthService marketDepthService,
            MarketDataProviderRegistry providerRegistry,
            MarketDataCacheService cacheService,
            MarketIntelligenceService intelligenceService) {
        this.sessionService = sessionService;
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
        this.candleRepository = candleRepository;
        this.indicatorService = indicatorService;
        this.marketDepthService = marketDepthService;
        this.providerRegistry = providerRegistry;
        this.cacheService = cacheService;
        this.intelligenceService = intelligenceService;
    }

    @GetMapping("/markets")
    public ApiResponse<List<Map<String, Object>>> markets() {
        var statuses = sessionService.getAllStatuses();
        return ApiResponse.ok(statuses.values().stream().map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("exchangeCode", s.exchangeCode());
            m.put("timezone", s.timezone());
            m.put("localTime", s.localTime());
            m.put("status", s.status());
            m.put("is24x7", s.is24x7());
            m.put("tradingAllowed", s.tradingAllowed());
            return m;
        }).toList());
    }

    @GetMapping("/markets/status")
    public ApiResponse<Map<String, MarketSessionService.MarketSessionStatus>> marketStatus() {
        return ApiResponse.ok(sessionService.getAllStatuses());
    }

    @GetMapping("/markets/providers")
    public ApiResponse<List<MarketDataProviderDto>> providers() {
        String key = cacheService.namespaceKey("providers", "all", "catalog");
        List<MarketDataProviderDto> list = cacheService.getOrLoad(
                key,
                new TypeReference<List<MarketDataProviderDto>>() {},
                cacheService.getProviderTtl(),
                providerRegistry::listProviderCatalog
        );
        return ApiResponse.ok(list);
    }

    @GetMapping("/markets/overview")
    public ApiResponse<MarketOverviewDto> overview() {
        return ApiResponse.ok(intelligenceService.getOverview());
    }

    @GetMapping("/markets/movers")
    public ApiResponse<MarketMoversDto> movers(
            @RequestParam(defaultValue = "ALL") String exchange,
            @RequestParam(defaultValue = "ALL") String category,
            @RequestParam(defaultValue = "10") int limit) {
        return ApiResponse.ok(intelligenceService.getMovers(exchange, category, limit));
    }

    @GetMapping("/markets/instruments/{exchange}/{symbol}/detail")
    public ApiResponse<InstrumentDetailDto> instrumentDetail(
            @PathVariable String exchange,
            @PathVariable String symbol) {
        return ApiResponse.ok(intelligenceService.getInstrumentDetail(exchange, symbol));
    }

    @GetMapping("/markets/indices")
    public ApiResponse<List<MarketQuote>> indices() {
        List<Instrument> idx = instrumentRepository.findByIndexTrueOrderByExchangeCodeAscSymbolAsc();
        List<MarketQuote> quotes = new ArrayList<>();
        for (Instrument i : idx) {
            quoteRepository.findByInstrumentId(i.getId()).ifPresent(quotes::add);
        }
        return ApiResponse.ok(quotes);
    }

    @GetMapping("/market/quotes/{symbol}")
    public ApiResponse<MarketQuote> quote(
            @PathVariable String symbol,
            @RequestParam(required = false) String exchange) {
        MarketQuote q = (exchange != null && !exchange.isBlank()
                ? quoteRepository.findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase(symbol, exchange)
                : quoteRepository.findFirstBySymbolIgnoreCaseOrderByUpdatedAtDesc(symbol))
                .orElseThrow(() -> new TradeXException("Quote not found for symbol: " + symbol, HttpStatus.NOT_FOUND));
        return ApiResponse.ok(q);
    }

    @GetMapping("/market/candles/{symbol}")
    public ApiResponse<Map<String, Object>> candles(
            @PathVariable String symbol,
            @RequestParam(required = false) String exchange,
            @RequestParam(defaultValue = "1D") String timeframe,
            @RequestParam(defaultValue = "true") boolean includeIndicators) {
        Instrument inst = (exchange != null && !exchange.isBlank()
                ? instrumentRepository.findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase(symbol, exchange)
                : instrumentRepository.findFirstBySymbolIgnoreCase(symbol))
                .orElseThrow(() -> new TradeXException("Instrument not found: " + symbol, HttpStatus.NOT_FOUND));
        List<OhlcvCandle> list = candleRepository.findByInstrumentIdAndTimeframeOrderByOpenTimeAsc(inst.getId(), "1D");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("symbol", inst.getSymbol());
        payload.put("exchangeCode", inst.getExchangeCode());
        payload.put("requestedTimeframe", timeframe);
        payload.put("timeframe", "1D");
        payload.put("source", list.isEmpty() ? "UNAVAILABLE" : list.get(0).getSource());
        payload.put("candles", list.stream().map(c -> Map.of(
                "time", c.getOpenTime().getEpochSecond(),
                "open", c.getOpenPrice(),
                "high", c.getHighPrice(),
                "low", c.getLowPrice(),
                "close", c.getClosePrice(),
                "volume", c.getVolume()
        )).toList());
        if (includeIndicators && !list.isEmpty()) {
            payload.put("indicators", indicatorService.computeIndicators(list));
        }
        return ApiResponse.ok(payload);
    }

    @GetMapping({"/market/depth/{symbol}", "/markets/depth/{symbol}"})
    public ApiResponse<MarketDepthResponse> depth(
            @PathVariable String symbol,
            @RequestParam(required = false) String exchange,
            @RequestParam(required = false) String scenario) {
        return ApiResponse.ok(marketDepthService.getDepth(symbol, exchange, scenario));
    }

    @GetMapping("/markets/depth/{symbol}/history")
    public ApiResponse<List<MarketDepthResponse>> depthHistory(
            @PathVariable String symbol,
            @RequestParam(required = false) String exchange,
            @RequestParam(required = false) String scenario,
            @RequestParam(defaultValue = "10") int limit) {
        return ApiResponse.ok(marketDepthService.getDepthHistory(symbol, exchange, scenario, limit));
    }

    @GetMapping("/execution/scenarios")
    public ApiResponse<List<ExecutionScenario>> executionScenarios() {
        return ApiResponse.ok(marketDepthService.listActiveScenarios());
    }

    @GetMapping("/market/heatmap")
    public ApiResponse<List<Map<String, Object>>> heatmap(@RequestParam(required = false) String exchange) {
        List<Instrument> items = (exchange != null && !exchange.isBlank())
                ? instrumentRepository.findByExchangeCodeIgnoreCaseOrderBySymbolAsc(exchange)
                : instrumentRepository.findAll();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Instrument i : items) {
            if (i.isIndex()) continue;
            quoteRepository.findByInstrumentId(i.getId()).ifPresent(q -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("symbol", i.getSymbol());
                m.put("name", i.getDisplayName());
                m.put("exchangeCode", i.getExchangeCode());
                m.put("sector", i.getSector() == null ? "Other" : i.getSector());
                m.put("currency", i.getCurrency());
                m.put("lastPrice", q.getLastPrice());
                m.put("changePercent", q.getChangePercent());
                m.put("volume", q.getVolume());
                m.put("freshness", q.getFreshness());
                out.add(m);
            });
        }
        return ApiResponse.ok(out);
    }
}
