package com.tradex.watchlist.controller;

import com.tradex.alert.entity.PriceAlert;
import com.tradex.alert.repository.PriceAlertRepository;
import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.exception.TradeXException;
import com.tradex.common.response.ApiResponse;
import com.tradex.instrument.entity.Instrument;
import com.tradex.instrument.repository.InstrumentRepository;
import com.tradex.market.entity.MarketQuote;
import com.tradex.market.repository.MarketQuoteRepository;
import com.tradex.watchlist.entity.Watchlist;
import com.tradex.watchlist.entity.WatchlistItem;
import com.tradex.watchlist.repository.WatchlistItemRepository;
import com.tradex.watchlist.repository.WatchlistRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/watchlists")
public class WatchlistController {

    private final WatchlistRepository watchlistRepository;
    private final WatchlistItemRepository itemRepository;
    private final InstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;
    private final PriceAlertRepository alertRepository;

    public WatchlistController(
            WatchlistRepository watchlistRepository,
            WatchlistItemRepository itemRepository,
            InstrumentRepository instrumentRepository,
            MarketQuoteRepository quoteRepository,
            PriceAlertRepository alertRepository) {
        this.watchlistRepository = watchlistRepository;
        this.itemRepository = itemRepository;
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
        this.alertRepository = alertRepository;
    }

    public record ReorderItemsRequest(List<UUID> itemIds) {}

    @GetMapping
    @Transactional(readOnly = true)
    public ApiResponse<List<Map<String, Object>>> list() {
        UUID userId = SecurityUtils.currentUserId();
        List<Watchlist> lists = watchlistRepository.findByUserIdOrderBySortOrderAscCreatedAtAsc(userId);
        if (lists.isEmpty()) return ApiResponse.ok(List.of());

        // Batch-load instruments, quotes, and active alerts (eliminates N+1)
        Map<UUID, Instrument> instMap = instrumentRepository.findAll().stream()
                .collect(Collectors.toMap(Instrument::getId, Function.identity(), (a, b) -> a));
        Map<UUID, MarketQuote> quoteMap = quoteRepository.findAll().stream()
                .collect(Collectors.toMap(MarketQuote::getInstrumentId, Function.identity(), (a, b) -> a));
        Map<UUID, Long> activeAlertsByInst = alertRepository.findByUserIdAndEnabledTrue(userId).stream()
                .collect(Collectors.groupingBy(PriceAlert::getInstrumentId, Collectors.counting()));

        List<Map<String, Object>> result = new ArrayList<>();
        for (Watchlist w : lists) {
            List<WatchlistItem> items = itemRepository.findByWatchlistIdOrderBySortOrderAscAddedAtAsc(w.getId());
            List<Map<String, Object>> itemViews = new ArrayList<>();
            BigDecimal sumChange = BigDecimal.ZERO;
            int pricedCount = 0;
            Map<String, Object> best = null;
            Map<String, Object> worst = null;

            for (WatchlistItem it : items) {
                Instrument inst = instMap.get(it.getInstrumentId());
                if (inst == null) continue;
                MarketQuote q = quoteMap.get(inst.getId());
                BigDecimal chgPct = (q != null && q.getChangePercent() != null) ? q.getChangePercent() : null;
                BigDecimal chgAmt = (q != null && q.getChangeAmount() != null) ? q.getChangeAmount() : null;

                Map<String, Object> iv = new LinkedHashMap<>();
                iv.put("id", it.getId());
                iv.put("instrumentId", inst.getId());
                iv.put("symbol", inst.getSymbol());
                iv.put("displayName", inst.getDisplayName());
                iv.put("exchangeCode", inst.getExchangeCode());
                iv.put("currency", inst.getCurrency());
                iv.put("sortOrder", it.getSortOrder());
                iv.put("notes", it.getNotes());
                iv.put("lastPrice", q != null ? q.getLastPrice() : inst.getReferencePrice());
                iv.put("changeAmount", chgAmt != null ? chgAmt : BigDecimal.ZERO);
                iv.put("changePercent", chgPct != null ? chgPct : BigDecimal.ZERO);
                iv.put("freshness", q != null ? q.getFreshness() : "UNAVAILABLE");
                iv.put("source", q != null ? q.getSource() : "UNAVAILABLE");
                iv.put("activeAlertCount", activeAlertsByInst.getOrDefault(inst.getId(), 0L));
                itemViews.add(iv);

                if (chgPct != null) {
                    sumChange = sumChange.add(chgPct);
                    pricedCount++;
                    if (best == null || chgPct.compareTo((BigDecimal) best.get("changePercent")) > 0) best = iv;
                    if (worst == null || chgPct.compareTo((BigDecimal) worst.get("changePercent")) < 0) worst = iv;
                }
            }

            Map<String, Object> intelligence = new LinkedHashMap<>();
            intelligence.put("avgChangePercent", pricedCount > 0
                    ? sumChange.divide(BigDecimal.valueOf(pricedCount), 2, RoundingMode.HALF_UP) : null);
            intelligence.put("bestPerformer", best != null ? Map.of("symbol", best.get("symbol"), "exchangeCode", best.get("exchangeCode"), "changePercent", best.get("changePercent")) : null);
            intelligence.put("worstPerformer", worst != null ? Map.of("symbol", worst.get("symbol"), "exchangeCode", worst.get("exchangeCode"), "changePercent", worst.get("changePercent")) : null);
            intelligence.put("pricedItems", pricedCount);

            Map<String, Object> wm = new LinkedHashMap<>();
            wm.put("id", w.getId());
            wm.put("name", w.getName());
            wm.put("description", w.getDescription());
            wm.put("isDefault", w.isDefault());
            wm.put("items", itemViews);
            wm.put("intelligence", intelligence);
            result.add(wm);
        }
        return ApiResponse.ok(result);
    }

    @PostMapping
    public ApiResponse<Watchlist> create(@RequestBody Map<String, String> body) {
        UUID userId = SecurityUtils.currentUserId();
        String name = body.getOrDefault("name", "").trim();
        if (name.isEmpty()) throw new TradeXException("Watchlist name is required", HttpStatus.BAD_REQUEST);
        Watchlist w = new Watchlist();
        w.setUserId(userId);
        w.setName(name);
        w.setDescription(body.get("description"));
        return ApiResponse.ok("Watchlist created", watchlistRepository.save(w));
    }

    @PutMapping("/{id}")
    public ApiResponse<Watchlist> rename(@PathVariable UUID id, @RequestBody Map<String, Object> body) {
        Watchlist w = watchlistRepository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Watchlist not found", HttpStatus.NOT_FOUND));
        if (body.containsKey("name") && body.get("name") != null) {
            String name = String.valueOf(body.get("name")).trim();
            if (!name.isEmpty()) w.setName(name);
        }
        if (body.containsKey("description")) {
            w.setDescription(body.get("description") == null ? null : String.valueOf(body.get("description")));
        }
        if (body.containsKey("isDefault") && Boolean.TRUE.equals(body.get("isDefault"))) {
            w.setDefault(true);
        }
        return ApiResponse.ok(watchlistRepository.save(w));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        Watchlist w = watchlistRepository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Watchlist not found", HttpStatus.NOT_FOUND));
        watchlistRepository.delete(w);
        return ApiResponse.ok("Watchlist deleted", null);
    }

    @PostMapping("/{id}/items")
    public ApiResponse<WatchlistItem> addItem(@PathVariable UUID id, @RequestBody Map<String, String> body) {
        Watchlist w = watchlistRepository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Watchlist not found", HttpStatus.NOT_FOUND));
        String symbol = body.getOrDefault("symbol", "").trim();
        String exchange = body.getOrDefault("exchangeCode", "NSE").trim();
        Instrument inst = instrumentRepository.findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase(symbol, exchange)
                .orElseThrow(() -> new TradeXException("Instrument not found", HttpStatus.NOT_FOUND));
        var existing = itemRepository.findByWatchlistIdAndInstrumentId(w.getId(), inst.getId());
        if (existing.isPresent()) return ApiResponse.ok("Already in watchlist", existing.get());
        int nextOrder = itemRepository.findByWatchlistIdOrderBySortOrderAscAddedAtAsc(w.getId()).size();
        WatchlistItem item = new WatchlistItem();
        item.setWatchlistId(w.getId());
        item.setInstrumentId(inst.getId());
        item.setSortOrder(nextOrder);
        item.setNotes(body.get("notes"));
        return ApiResponse.ok("Added to watchlist", itemRepository.save(item));
    }

    @PostMapping("/{id}/items/reorder")
    @Transactional
    public ApiResponse<List<WatchlistItem>> reorder(@PathVariable UUID id, @RequestBody ReorderItemsRequest req) {
        Watchlist w = watchlistRepository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Watchlist not found", HttpStatus.NOT_FOUND));
        if (req == null || req.itemIds() == null || req.itemIds().isEmpty()) {
            throw new TradeXException("itemIds list is required", HttpStatus.BAD_REQUEST);
        }
        List<WatchlistItem> current = itemRepository.findByWatchlistIdOrderBySortOrderAscAddedAtAsc(w.getId());
        Map<UUID, WatchlistItem> byId = current.stream().collect(Collectors.toMap(WatchlistItem::getId, Function.identity()));
        Set<UUID> requested = new LinkedHashSet<>(req.itemIds());
        if (requested.size() != req.itemIds().size()) {
            throw new TradeXException("Duplicate item IDs in reorder payload", HttpStatus.BAD_REQUEST);
        }
        if (requested.size() != byId.size() || !byId.keySet().containsAll(requested)) {
            throw new TradeXException("Reorder payload must contain exact items belonging to this watchlist", HttpStatus.BAD_REQUEST);
        }
        int order = 0;
        List<WatchlistItem> updated = new ArrayList<>();
        for (UUID itemId : requested) {
            WatchlistItem it = byId.get(itemId);
            it.setSortOrder(order++);
            updated.add(it);
        }
        return ApiResponse.ok("Watchlist reordered", itemRepository.saveAll(updated));
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public ApiResponse<Void> removeItem(@PathVariable UUID id, @PathVariable UUID itemId) {
        Watchlist w = watchlistRepository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Watchlist not found", HttpStatus.NOT_FOUND));
        WatchlistItem item = itemRepository.findById(itemId)
                .orElseThrow(() -> new TradeXException("Watchlist item not found", HttpStatus.NOT_FOUND));
        if (!item.getWatchlistId().equals(w.getId())) {
            throw new TradeXException("Watchlist item not found", HttpStatus.NOT_FOUND);
        }
        itemRepository.delete(item);
        return ApiResponse.ok("Removed from watchlist", null);
    }
}
