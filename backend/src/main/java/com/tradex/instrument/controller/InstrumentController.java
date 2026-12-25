package com.tradex.instrument.controller;

import com.tradex.common.exception.TradeXException;
import com.tradex.common.response.ApiResponse;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.repository.MarketQuoteRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/instruments")
public class InstrumentController {

    private final InstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;

    public InstrumentController(InstrumentRepository instrumentRepository, MarketQuoteRepository quoteRepository) {
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
    }

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list(
            @RequestParam(required = false) String exchange,
            @RequestParam(required = false) String assetClass,
            @RequestParam(required = false) String q) {
        String exFilter = blankToNull(exchange);
        String acFilter = blankToNull(assetClass);
        String qFilter = blankToNull(q);

        // Null-safe filtering avoids PostgreSQL untyped NULL bytea error with UPPER(:param)
        List<Instrument> items = instrumentRepository.findAll().stream()
                .filter(i -> exFilter == null || i.getExchangeCode().equalsIgnoreCase(exFilter))
                .filter(i -> acFilter == null || i.getAssetClassCode().equalsIgnoreCase(acFilter))
                .filter(i -> qFilter == null
                        || i.getSymbol().toLowerCase().contains(qFilter.toLowerCase())
                        || i.getDisplayName().toLowerCase().contains(qFilter.toLowerCase()))
                .sorted(Comparator.comparing(Instrument::isIndex).reversed()
                        .thenComparing(Instrument::getExchangeCode)
                        .thenComparing(Instrument::getSymbol))
                .toList();

        Map<UUID, MarketQuote> quoteMap = quoteRepository.findAll().stream()
                .collect(Collectors.toMap(MarketQuote::getInstrumentId, Function.identity(), (a, b) -> a));

        List<Map<String, Object>> result = items.stream().map(inst -> toView(inst, quoteMap.get(inst.getId()))).toList();
        return ApiResponse.ok(result);
    }

    @GetMapping("/search")
    public ApiResponse<List<Map<String, Object>>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String exchange) {
        return list(exchange, null, q);
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> getById(@PathVariable UUID id) {
        Instrument inst = instrumentRepository.findById(id)
                .orElseThrow(() -> new TradeXException("Instrument not found", HttpStatus.NOT_FOUND));
        MarketQuote q = quoteRepository.findByInstrumentId(id).orElse(null);
        return ApiResponse.ok(toView(inst, q));
    }

    private Map<String, Object> toView(Instrument i, MarketQuote q) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("symbol", i.getSymbol());
        m.put("displayName", i.getDisplayName());
        m.put("exchangeCode", i.getExchangeCode());
        m.put("assetClassCode", i.getAssetClassCode());
        m.put("currency", i.getCurrency());
        m.put("sector", i.getSector());
        m.put("industry", i.getIndustry());
        m.put("lotSize", i.getLotSize());
        m.put("tickSize", i.getTickSize());
        m.put("minQuantity", i.getMinQuantity());
        m.put("decimalPrecision", i.getDecimalPrecision());
        m.put("isIndex", i.isIndex());
        m.put("tradable", i.isTradable());
        if (q != null) {
            m.put("lastPrice", q.getLastPrice());
            m.put("previousClose", q.getPreviousClose());
            m.put("dayHigh", q.getDayHigh());
            m.put("dayLow", q.getDayLow());
            m.put("changeAmount", q.getChangeAmount());
            m.put("changePercent", q.getChangePercent());
            m.put("volume", q.getVolume());
            m.put("bidPrice", q.getBidPrice());
            m.put("askPrice", q.getAskPrice());
            m.put("freshness", q.getFreshness());
            m.put("source", q.getSource());
            m.put("quoteTimestamp", q.getQuoteTimestamp());
        } else {
            m.put("lastPrice", i.getReferencePrice());
            m.put("freshness", "UNAVAILABLE");
            m.put("source", "NONE");
        }
        return m;
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
