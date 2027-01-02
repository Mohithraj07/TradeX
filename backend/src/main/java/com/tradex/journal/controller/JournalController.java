package com.tradex.journal.controller;

import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.exception.TradeXException;
import com.tradex.common.response.ApiResponse;
import com.tradex.journal.entity.JournalEntry;
import com.tradex.journal.repository.JournalEntryRepository;
import com.tradex.order.entity.Trade;
import com.tradex.order.repository.OrderRepository;
import com.tradex.order.repository.TradeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/journal")
public class JournalController {

    private final JournalEntryRepository repository;
    private final TradeRepository tradeRepository;
    private final OrderRepository orderRepository;

    public JournalController(
            JournalEntryRepository repository,
            TradeRepository tradeRepository,
            OrderRepository orderRepository) {
        this.repository = repository;
        this.tradeRepository = tradeRepository;
        this.orderRepository = orderRepository;
    }

    @GetMapping
    public ApiResponse<List<JournalEntry>> list() {
        return ApiResponse.ok(repository.findByUserIdOrderByCreatedAtDesc(SecurityUtils.currentUserId()));
    }

    @PostMapping
    public ApiResponse<JournalEntry> create(@RequestBody JournalEntry entry) {
        UUID userId = SecurityUtils.currentUserId();
        validateLinksAndFields(userId, entry);
        entry.setId(null);
        entry.setUserId(userId);
        if (entry.getEntryType() == null || entry.getEntryType().isBlank()) entry.setEntryType("TRADE_REVIEW");
        if (entry.getReviewStatus() == null || entry.getReviewStatus().isBlank()) entry.setReviewStatus("OPEN");
        return ApiResponse.ok("Journal entry saved", repository.save(entry));
    }

    @PutMapping("/{id}")
    public ApiResponse<JournalEntry> update(@PathVariable UUID id, @RequestBody JournalEntry req) {
        UUID userId = SecurityUtils.currentUserId();
        JournalEntry existing = repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new TradeXException("Journal entry not found", HttpStatus.NOT_FOUND));
        validateLinksAndFields(userId, req);
        existing.setTradeId(req.getTradeId());
        existing.setOrderId(req.getOrderId());
        if (req.getEntryType() != null && !req.getEntryType().isBlank()) existing.setEntryType(req.getEntryType());
        existing.setSymbol(req.getSymbol());
        existing.setExchangeCode(req.getExchangeCode());
        existing.setStrategy(req.getStrategy());
        existing.setSetupDescription(req.getSetupDescription());
        existing.setEntryReason(req.getEntryReason());
        existing.setExitReason(req.getExitReason());
        existing.setTargetPrice(req.getTargetPrice());
        existing.setStopLoss(req.getStopLoss());
        existing.setActualPnlInr(req.getActualPnlInr());
        existing.setMistakes(req.getMistakes());
        existing.setMistakeTags(req.getMistakeTags());
        existing.setEmotionTags(req.getEmotionTags());
        existing.setRating(req.getRating());
        if (req.getReviewStatus() != null && !req.getReviewStatus().isBlank()) existing.setReviewStatus(req.getReviewStatus());
        existing.setLessonsLearned(req.getLessonsLearned());
        existing.setNotes(req.getNotes());
        existing.setSentiment(req.getSentiment());
        return ApiResponse.ok("Journal entry updated", repository.save(existing));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        JournalEntry existing = repository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Journal entry not found", HttpStatus.NOT_FOUND));
        repository.delete(existing);
        return ApiResponse.ok("Journal entry deleted", null);
    }

    @GetMapping("/insights")
    @Transactional(readOnly = true)
    public ApiResponse<Map<String, Object>> insights() {
        UUID userId = SecurityUtils.currentUserId();
        List<JournalEntry> entries = repository.findByUserIdOrderByCreatedAtDesc(userId);
        List<Trade> trades = tradeRepository.findByUserIdOrderByExecutedAtDesc(userId);
        Map<UUID, Trade> tradeMap = trades.stream().collect(Collectors.toMap(Trade::getId, Function.identity()));

        long reviewed = entries.stream().filter(e -> "REVIEWED".equalsIgnoreCase(e.getReviewStatus())).count();
        long linkedTradesCount = entries.stream().filter(e -> e.getTradeId() != null && tradeMap.containsKey(e.getTradeId())).count();

        OptionalDouble avgRating = entries.stream()
                .map(JournalEntry::getRating)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average();

        BigDecimal linkedPnl = entries.stream()
                .map(JournalEntry::getTradeId)
                .filter(Objects::nonNull)
                .distinct()
                .map(tradeMap::get)
                .filter(Objects::nonNull)
                .map(Trade::getRealizedPnlInr)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(4, RoundingMode.HALF_UP);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalEntries", entries.size());
        out.put("reviewedEntries", reviewed);
        out.put("unreviewedEntries", entries.size() - reviewed);
        out.put("totalUserTrades", trades.size());
        out.put("tradesWithJournalEntries", linkedTradesCount);
        out.put("averageRating", avgRating.isPresent() ? BigDecimal.valueOf(avgRating.getAsDouble()).setScale(2, RoundingMode.HALF_UP) : null);
        out.put("linkedRealizedPnlInr", linkedPnl);
        out.put("disclaimer", "Insights aggregate only explicitly linked user trades and journal entries. Not psychological or financial advice.");
        return ApiResponse.ok(out);
    }

    @GetMapping("/insights/strategies")
    @Transactional(readOnly = true)
    public ApiResponse<List<Map<String, Object>>> strategyInsights() {
        UUID userId = SecurityUtils.currentUserId();
        List<JournalEntry> entries = repository.findByUserIdOrderByCreatedAtDesc(userId);
        Map<UUID, Trade> tradeMap = tradeRepository.findByUserIdOrderByExecutedAtDesc(userId).stream()
                .collect(Collectors.toMap(Trade::getId, Function.identity()));

        Map<String, List<JournalEntry>> byStrat = entries.stream()
                .collect(Collectors.groupingBy(e -> (e.getStrategy() == null || e.getStrategy().isBlank()) ? "UNSPECIFIED" : e.getStrategy().trim()));

        List<Map<String, Object>> out = new ArrayList<>();
        for (var e : byStrat.entrySet()) {
            BigDecimal pnl = BigDecimal.ZERO;
            long wins = 0;
            long linked = 0;
            for (JournalEntry j : e.getValue()) {
                if (j.getTradeId() != null && tradeMap.containsKey(j.getTradeId())) {
                    Trade t = tradeMap.get(j.getTradeId());
                    pnl = pnl.add(t.getRealizedPnlInr());
                    if (t.getRealizedPnlInr().compareTo(BigDecimal.ZERO) > 0) wins++;
                    linked++;
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("strategy", e.getKey());
            m.put("entryCount", e.getValue().size());
            m.put("linkedTradeCount", linked);
            m.put("winningLinkedTrades", wins);
            m.put("linkedRealizedPnlInr", pnl.setScale(4, RoundingMode.HALF_UP));
            out.add(m);
        }
        out.sort(Comparator.comparing((Map<String, Object> m) -> (Integer) m.get("entryCount")).reversed());
        return ApiResponse.ok(out);
    }

    @GetMapping("/insights/mistakes")
    @Transactional(readOnly = true)
    public ApiResponse<List<Map<String, Object>>> mistakeInsights() {
        UUID userId = SecurityUtils.currentUserId();
        List<JournalEntry> entries = repository.findByUserIdOrderByCreatedAtDesc(userId);
        Map<String, Long> freq = new HashMap<>();
        for (JournalEntry j : entries) {
            if (j.getMistakeTags() != null && !j.getMistakeTags().isBlank()) {
                for (String tag : j.getMistakeTags().split(",")) {
                    String clean = tag.trim();
                    if (!clean.isEmpty()) freq.merge(clean, 1L, Long::sum);
                }
            }
        }
        return ApiResponse.ok(freq.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("mistakeTag", e.getKey());
                    m.put("count", e.getValue());
                    return m;
                })
                .toList());
    }

    @GetMapping("/insights/performance")
    @Transactional(readOnly = true)
    public ApiResponse<Map<String, Object>> performanceInsights() {
        UUID userId = SecurityUtils.currentUserId();
        List<JournalEntry> entries = repository.findByUserIdOrderByCreatedAtDesc(userId);
        Map<UUID, Trade> tradeMap = tradeRepository.findByUserIdOrderByExecutedAtDesc(userId).stream()
                .collect(Collectors.toMap(Trade::getId, Function.identity()));

        long winJournaled = 0, lossJournaled = 0, unlinked = 0;
        BigDecimal winPnl = BigDecimal.ZERO, lossPnl = BigDecimal.ZERO;

        for (JournalEntry j : entries) {
            if (j.getTradeId() == null || !tradeMap.containsKey(j.getTradeId())) {
                unlinked++;
                continue;
            }
            BigDecimal pnl = tradeMap.get(j.getTradeId()).getRealizedPnlInr();
            if (pnl.compareTo(BigDecimal.ZERO) > 0) {
                winJournaled++;
                winPnl = winPnl.add(pnl);
            } else if (pnl.compareTo(BigDecimal.ZERO) < 0) {
                lossJournaled++;
                lossPnl = lossPnl.add(pnl);
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("winningJournaledTrades", winJournaled);
        out.put("losingJournaledTrades", lossJournaled);
        out.put("unlinkedEntries", unlinked);
        out.put("winningPnlInr", winPnl.setScale(4, RoundingMode.HALF_UP));
        out.put("losingPnlInr", lossPnl.setScale(4, RoundingMode.HALF_UP));
        return ApiResponse.ok(out);
    }

    private void validateLinksAndFields(UUID userId, JournalEntry req) {
        if (req.getRating() != null && (req.getRating() < 1 || req.getRating() > 5)) {
            throw new TradeXException("Rating must be between 1 and 5", HttpStatus.BAD_REQUEST);
        }
        if (req.getTradeId() != null) {
            tradeRepository.findByIdAndUserId(req.getTradeId(), userId)
                    .orElseThrow(() -> new TradeXException("Linked trade not found", HttpStatus.NOT_FOUND));
        }
        if (req.getOrderId() != null) {
            orderRepository.findByIdAndUserId(req.getOrderId(), userId)
                    .orElseThrow(() -> new TradeXException("Linked order not found", HttpStatus.NOT_FOUND));
        }
    }
}
