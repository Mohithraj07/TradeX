package com.tradex.learning.controller;

import com.tradex.auth.security.SecurityUtils;
import com.tradex.common.exception.TradeXException;
import com.tradex.common.response.ApiResponse;
import com.tradex.learning.entity.LearningModule;
import com.tradex.learning.entity.LearningProgress;
import com.tradex.learning.repository.LearningModuleRepository;
import com.tradex.learning.repository.LearningProgressRepository;
import com.tradex.learning.service.LearningAcademyService;
import org.springframework.http.HttpStatus;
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
    private final LearningAcademyService academyService;

    public LearningController(LearningModuleRepository moduleRepository,
                              LearningProgressRepository progressRepository,
                              LearningAcademyService academyService) {
        this.moduleRepository = moduleRepository;
        this.progressRepository = progressRepository;
        this.academyService = academyService;
    }

    // --- Legacy endpoints (preserved 100% for backward compatibility) ---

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

    // --- TradeX Financial Education Academy (v1.2.0) ---

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(academyService.getOverview(SecurityUtils.currentUserId()));
    }

    @GetMapping("/dashboard")
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.ok(academyService.getDashboard(SecurityUtils.currentUserId()));
    }

    @GetMapping("/tracks")
    public ApiResponse<List<Map<String, Object>>> tracks(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String q) {
        return ApiResponse.ok(academyService.listTracks(SecurityUtils.currentUserId(), type, difficulty, q));
    }

    @GetMapping("/tracks/{slug}")
    public ApiResponse<Map<String, Object>> trackDetail(@PathVariable String slug) {
        return ApiResponse.ok(academyService.getTrackDetail(SecurityUtils.currentUserId(), slug));
    }

    @PostMapping("/tracks/{slug}/enroll")
    public ApiResponse<Map<String, Object>> enrollTrack(@PathVariable String slug) {
        return ApiResponse.ok(academyService.enrollTrack(SecurityUtils.currentUserId(), slug));
    }

    @GetMapping("/tracks/{slug}/exam")
    public ApiResponse<Map<String, Object>> trackExam(
            @PathVariable String slug,
            @RequestParam(defaultValue = "8") int limit) {
        return ApiResponse.ok(academyService.getTrackExam(slug, limit));
    }

    @GetMapping("/lessons")
    public ApiResponse<List<Map<String, Object>>> searchLessons(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String trackSlug,
            @RequestParam(required = false) Boolean bookmarked) {
        return ApiResponse.ok(academyService.searchLessons(
                SecurityUtils.currentUserId(), q, difficulty, trackSlug, bookmarked));
    }

    @GetMapping("/lessons/{slug}")
    public ApiResponse<Map<String, Object>> lessonDetail(@PathVariable String slug) {
        return ApiResponse.ok(academyService.getLessonDetail(SecurityUtils.currentUserId(), slug));
    }

    @PostMapping("/lessons/{slug}/progress")
    public ApiResponse<Map<String, Object>> updateLessonProgress(
            @PathVariable String slug,
            @RequestBody Map<String, Object> body) {
        int pct;
        try {
            Object rawPct = body.getOrDefault("progressPct", "100");
            if (rawPct == null) {
                throw new TradeXException("progressPct must be an integer between 0 and 100.", HttpStatus.BAD_REQUEST, "INVALID_PROGRESS_PCT");
            }
            pct = Integer.parseInt(String.valueOf(rawPct).trim());
        } catch (NumberFormatException e) {
            throw new TradeXException("progressPct must be an integer between 0 and 100.", HttpStatus.BAD_REQUEST, "INVALID_PROGRESS_PCT");
        }
        Boolean exDone = body.containsKey("exerciseCompleted") && body.get("exerciseCompleted") != null
                ? Boolean.valueOf(String.valueOf(body.get("exerciseCompleted")))
                : null;
        return ApiResponse.ok(academyService.updateLessonProgress(
                SecurityUtils.currentUserId(), slug, pct, exDone));
    }

    @PostMapping("/lessons/{slug}/bookmark")
    public ApiResponse<Map<String, Object>> toggleBookmark(@PathVariable String slug) {
        return ApiResponse.ok(academyService.toggleBookmark(SecurityUtils.currentUserId(), slug));
    }

    @PutMapping("/lessons/{slug}/note")
    public ApiResponse<Map<String, Object>> saveNote(
            @PathVariable String slug,
            @RequestBody Map<String, Object> body) {
        String content = body.get("content") == null ? "" : body.get("content").toString();
        return ApiResponse.ok(academyService.saveNote(SecurityUtils.currentUserId(), slug, content));
    }

    @PostMapping("/quizzes/submit")
    @SuppressWarnings("unchecked")
    public ApiResponse<Map<String, Object>> submitQuiz(@RequestBody Map<String, Object> body) {
        String attemptType = String.valueOf(body.getOrDefault("attemptType", "LESSON"));
        String trackSlug = String.valueOf(body.getOrDefault("trackSlug", ""));
        String lessonSlug = body.get("lessonSlug") == null ? null : body.get("lessonSlug").toString();
        Object rawAnswers = body.get("answers");
        Map<String, Object> answers;
        if (rawAnswers == null) {
            answers = Map.of();
        } else if (rawAnswers instanceof Map<?, ?> map) {
            answers = (Map<String, Object>) map;
        } else {
            throw new TradeXException("answers must be a JSON object mapping questionId to answer.", HttpStatus.BAD_REQUEST, "INVALID_ANSWERS_PAYLOAD");
        }
        return ApiResponse.ok(academyService.submitQuiz(
                SecurityUtils.currentUserId(), attemptType, trackSlug, lessonSlug, answers));
    }

    @GetMapping("/quizzes/history")
    public ApiResponse<List<Map<String, Object>>> quizHistory() {
        return ApiResponse.ok(academyService.getQuizHistory(SecurityUtils.currentUserId()));
    }

    @GetMapping("/certificates/{trackSlug}")
    public ApiResponse<Map<String, Object>> certificate(@PathVariable String trackSlug) {
        return ApiResponse.ok(academyService.getCertificate(SecurityUtils.currentUserId(), trackSlug));
    }
}
