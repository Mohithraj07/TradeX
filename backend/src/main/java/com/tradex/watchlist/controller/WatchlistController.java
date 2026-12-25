package com.tradex.watchlist.controller;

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
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/watchlists")
public class WatchlistController {

    private final WatchlistRepository watchlistRepository;
    private final WatchlistItemRepository itemRepository;
    private final InstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;

    public WatchlistController(
            WatchlistRepository watchlistRepository,
            WatchlistItemRepository itemRepository,
            InstrumentRepository instrumentRepository,
            MarketQuoteRepository quoteRepository) {
        this.watchlistRepository = watchlistRepository;
        this.itemRepository = itemRepository;
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
    }

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list() {
        UUID userId = SecurityUtils.currentUserId();
        List<Watchlist> lists = watchlistRepository.findByUserIdOrderBySortOrderAscCreatedAtAsc(userId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Watchlist w : lists) {
            List<WatchlistItem> items = itemRepository.findByWatchlistIdOrderBySortOrderAscAddedAtAsc(w.getId());
            List<Map<String, Object>> itemViews = new ArrayList<>();
            for (WatchlistItem it : items) {
                Instrument inst = instrumentRepository.findById(it.getInstrumentId()).orElse(null);
                if (inst == null) continue;
                MarketQuote q = quoteRepository.findByInstrumentId(inst.getId()).orElse(null);
                Map<String, Object> iv = new LinkedHashMap<>();
                iv.put("id", it.getId());
                iv.put("instrumentId", inst.getId());
                iv.put("symbol", inst.getSymbol());
                iv.put("displayName", inst.getDisplayName());
                iv.put("exchangeCode", inst.getExchangeCode());
                iv.put("currency", inst.getCurrency());
                iv.put("notes", it.getNotes());
                iv.put("lastPrice", q != null ? q.getLastPrice() : inst.getReferencePrice());
                iv.put("changePercent", q != null ? q.getChangePercent() : 0);
                iv.put("freshness", q != null ? q.getFreshness() : "UNAVAILABLE");
                itemViews.add(iv);
            }
            Map<String, Object> wm = new LinkedHashMap<>();
            wm.put("id", w.getId());
            wm.put("name", w.getName());
            wm.put("description", w.getDescription());
            wm.put("items", itemViews);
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
    public ApiResponse<Watchlist> rename(@PathVariable UUID id, @RequestBody Map<String, String> body) {
        Watchlist w = watchlistRepository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Watchlist not found", HttpStatus.NOT_FOUND));
        String name = body.getOrDefault("name", "").trim();
        if (!name.isEmpty()) w.setName(name);
        if (body.containsKey("description")) w.setDescription(body.get("description"));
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
        String symbol = body.getOrDefault("symbol", "");
        String exchange = body.getOrDefault("exchangeCode", "NSE");
        Instrument inst = instrumentRepository.findBySymbolIgnoreCaseAndExchangeCodeIgnoreCase(symbol, exchange)
                .orElseThrow(() -> new TradeXException("Instrument not found", HttpStatus.NOT_FOUND));
        var existing = itemRepository.findByWatchlistIdAndInstrumentId(w.getId(), inst.getId());
        if (existing.isPresent()) return ApiResponse.ok("Already in watchlist", existing.get());
        WatchlistItem item = new WatchlistItem();
        item.setWatchlistId(w.getId());
        item.setInstrumentId(inst.getId());
        item.setNotes(body.get("notes"));
        return ApiResponse.ok("Added to watchlist", itemRepository.save(item));
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public ApiResponse<Void> removeItem(@PathVariable UUID id, @PathVariable UUID itemId) {
        Watchlist w = watchlistRepository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Watchlist not found", HttpStatus.NOT_FOUND));
        WatchlistItem item = itemRepository.findById(itemId)
                .orElseThrow(() -> new TradeXException("Watchlist item not found", HttpStatus.NOT_FOUND));
        if (!item.getWatchlistId().equals(w.getId())) {
            throw new TradeXException("Watchlist item does not belong to this watchlist", HttpStatus.FORBIDDEN);
        }
        itemRepository.delete(item);
        return ApiResponse.ok("Removed from watchlist", null);
    }
}
