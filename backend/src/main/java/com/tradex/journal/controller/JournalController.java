package com.tradex.journal.controller;

import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.exception.TradeXException;
import com.tradex.common.response.ApiResponse;
import com.tradex.journal.entity.JournalEntry;
import com.tradex.journal.repository.JournalEntryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/journal")
public class JournalController {

    private final JournalEntryRepository repository;

    public JournalController(JournalEntryRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public ApiResponse<List<JournalEntry>> list() {
        return ApiResponse.ok(repository.findByUserIdOrderByCreatedAtDesc(SecurityUtils.currentUserId()));
    }

    @PostMapping
    public ApiResponse<JournalEntry> create(@RequestBody JournalEntry entry) {
        entry.setId(null);
        entry.setUserId(SecurityUtils.currentUserId());
        return ApiResponse.ok("Journal entry saved", repository.save(entry));
    }

    @PutMapping("/{id}")
    public ApiResponse<JournalEntry> update(@PathVariable UUID id, @RequestBody JournalEntry req) {
        JournalEntry existing = repository.findByIdAndUserId(id, SecurityUtils.currentUserId())
                .orElseThrow(() -> new TradeXException("Journal entry not found", HttpStatus.NOT_FOUND));
        existing.setSymbol(req.getSymbol());
        existing.setExchangeCode(req.getExchangeCode());
        existing.setStrategy(req.getStrategy());
        existing.setEntryReason(req.getEntryReason());
        existing.setExitReason(req.getExitReason());
        existing.setTargetPrice(req.getTargetPrice());
        existing.setStopLoss(req.getStopLoss());
        existing.setActualPnlInr(req.getActualPnlInr());
        existing.setMistakes(req.getMistakes());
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
}
