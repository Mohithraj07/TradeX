package com.tradex.learning.controller;

import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.response.ApiResponse;
import com.tradex.learning.entity.LearningModule;
import com.tradex.learning.entity.LearningProgress;
import com.tradex.learning.repository.LearningModuleRepository;
import com.tradex.learning.repository.LearningProgressRepository;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/learning")
public class LearningController {

    private final LearningModuleRepository moduleRepository;
    private final LearningProgressRepository progressRepository;

    public LearningController(LearningModuleRepository moduleRepository, LearningProgressRepository progressRepository) {
        this.moduleRepository = moduleRepository;
        this.progressRepository = progressRepository;
    }

    @GetMapping("/modules")
    public ApiResponse<List<LearningModule>> modules() {
        return ApiResponse.ok(moduleRepository.findAllByOrderBySortOrderAsc());
    }

    @GetMapping("/progress")
    public ApiResponse<List<LearningProgress>> progress() {
        return ApiResponse.ok(progressRepository.findByUserId(SecurityUtils.currentUserId()));
    }

    @PostMapping("/progress")
    public ApiResponse<LearningProgress> updateProgress(@RequestBody Map<String, Object> body) {
        UUID userId = SecurityUtils.currentUserId();
        UUID moduleId = UUID.fromString(body.get("moduleId").toString());
        int pct = Integer.parseInt(body.getOrDefault("progressPct", "100").toString());
        LearningProgress lp = progressRepository.findByUserIdAndModuleId(userId, moduleId)
                .orElseGet(() -> {
                    LearningProgress n = new LearningProgress();
                    n.setUserId(userId);
                    n.setModuleId(moduleId);
                    return n;
                });
        lp.setProgressPct(Math.min(100, Math.max(0, pct)));
        lp.setStatus(pct >= 100 ? "COMPLETED" : "IN_PROGRESS");
        if (pct >= 100 && lp.getCompletedAt() == null) lp.setCompletedAt(Instant.now());
        return ApiResponse.ok(progressRepository.save(lp));
    }
}
