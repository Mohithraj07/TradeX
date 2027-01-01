package com.tradex.learning.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradex.common.exception.TradeXException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class LearningAcademyService {

    private static final int PASS_THRESHOLD_PCT = 70;

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public LearningAcademyService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> getOverview(UUID userId) {
        int totalTracks = count("SELECT COUNT(*) FROM learning_tracks");
        int coreTracks = count("SELECT COUNT(*) FROM learning_tracks WHERE track_type = 'CORE'");
        int specialTracks = count("SELECT COUNT(*) FROM learning_tracks WHERE track_type = 'SPECIAL'");
        int totalLessons = count("SELECT COUNT(*) FROM learning_lessons");
        int totalQuestions = count("SELECT COUNT(*) FROM learning_quiz_questions");
        int totalSources = count("SELECT COUNT(*) FROM learning_sources");

        int completedLessons = count(
                "SELECT COUNT(*) FROM learning_lesson_progress WHERE user_id = ? AND status = 'COMPLETED'", userId);
        int enrolledTracks = count(
                "SELECT COUNT(*) FROM learning_enrollments WHERE user_id = ?", userId);
        int bookmarkedLessons = count(
                "SELECT COUNT(*) FROM learning_bookmarks WHERE user_id = ?", userId);
        int passedQuizzes = count(
                "SELECT COUNT(*) FROM learning_quiz_attempts WHERE user_id = ? AND passed = TRUE", userId);
        int totalAttempts = count(
                "SELECT COUNT(*) FROM learning_quiz_attempts WHERE user_id = ?", userId);

        int overallPct = totalLessons == 0 ? 0 : (int) Math.round((completedLessons * 100.0) / totalLessons);
        int streakDays = computeStreakDays(userId);

        List<Map<String, Object>> continueLearning = jdbc.queryForList("""
                SELECT l.slug, l.title, l.difficulty, l.duration_min AS "durationMin",
                       t.slug AS "trackSlug", t.title AS "trackTitle",
                       p.status, p.progress_pct AS "progressPct", p.updated_at AS "updatedAt"
                FROM learning_lesson_progress p
                JOIN learning_lessons l ON l.id = p.lesson_id
                JOIN learning_tracks t ON t.id = l.track_id
                WHERE p.user_id = ?
                ORDER BY p.updated_at DESC
                LIMIT 5
                """, userId);

        List<Map<String, Object>> recentlyCompleted = jdbc.queryForList("""
                SELECT l.slug, l.title, l.difficulty, t.slug AS "trackSlug", t.title AS "trackTitle",
                       p.completed_at AS "completedAt"
                FROM learning_lesson_progress p
                JOIN learning_lessons l ON l.id = p.lesson_id
                JOIN learning_tracks t ON t.id = l.track_id
                WHERE p.user_id = ? AND p.status = 'COMPLETED'
                ORDER BY p.completed_at DESC
                LIMIT 5
                """, userId);

        List<Map<String, Object>> achievements = jdbc.queryForList("""
                SELECT code, title, description, earned_at AS "earnedAt"
                FROM learning_achievements
                WHERE user_id = ?
                ORDER BY earned_at DESC
                """, userId);

        List<Map<String, Object>> recommended = getRecommendedTracks(userId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalTracks", totalTracks);
        out.put("coreTracks", coreTracks);
        out.put("specialTracks", specialTracks);
        out.put("totalLessons", totalLessons);
        out.put("totalQuestions", totalQuestions);
        out.put("totalSources", totalSources);
        out.put("completedLessons", completedLessons);
        out.put("overallProgressPct", overallPct);
        out.put("enrolledTracks", enrolledTracks);
        out.put("bookmarkedLessons", bookmarkedLessons);
        out.put("passedQuizzes", passedQuizzes);
        out.put("totalQuizAttempts", totalAttempts);
        out.put("streakDays", streakDays);
        out.put("continueLearning", continueLearning);
        out.put("recentlyCompleted", recentlyCompleted);
        out.put("recommendedTracks", recommended);
        out.put("achievements", achievements);
        out.put("certificateDisclaimer",
                "TradeX certificates confirm completion of TradeX educational modules only. " +
                "They are NOT government-recognized, SEBI-approved, or NISM certifications.");
        return out;
    }

    public List<Map<String, Object>> listTracks(UUID userId, String type, String difficulty, String query) {
        StringBuilder sql = new StringBuilder("""
                SELECT t.id, t.slug, t.track_number AS "trackNumber", t.title, t.description,
                       t.track_type AS "trackType", t.difficulty, t.icon,
                       t.estimated_hours AS "estimatedHours", t.prerequisites, t.sort_order AS "sortOrder",
                       (SELECT COUNT(*) FROM learning_lessons l WHERE l.track_id = t.id) AS "lessonCount",
                       (SELECT COUNT(*) FROM learning_quiz_questions q WHERE q.track_id = t.id) AS "questionCount",
                       (SELECT COUNT(*) FROM learning_lesson_progress p
                        JOIN learning_lessons l ON l.id = p.lesson_id
                        WHERE l.track_id = t.id AND p.user_id = ? AND p.status = 'COMPLETED') AS "completedCount",
                       (SELECT COUNT(*) FROM learning_enrollments e
                        WHERE e.track_id = t.id AND e.user_id = ?) AS "enrolledCount",
                       (SELECT COUNT(*) FROM learning_quiz_attempts qa
                        WHERE qa.track_id = t.id AND qa.user_id = ?
                          AND qa.attempt_type = 'TRACK_EXAM' AND qa.passed = TRUE) AS "examPassedCount"
                FROM learning_tracks t
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        params.add(userId);
        params.add(userId);
        params.add(userId);

        if (type != null && !type.isBlank() && !type.equalsIgnoreCase("ALL")) {
            sql.append(" AND UPPER(t.track_type) = ?");
            params.add(type.trim().toUpperCase(Locale.ROOT));
        }
        if (difficulty != null && !difficulty.isBlank() && !difficulty.equalsIgnoreCase("ALL")) {
            sql.append(" AND UPPER(t.difficulty) = ?");
            params.add(difficulty.trim().toUpperCase(Locale.ROOT));
        }
        sql.append(" ORDER BY t.sort_order ASC, t.track_number ASC");

        List<Map<String, Object>> rows = jdbc.queryForList(sql.toString(), params.toArray());
        String q = (query == null || query.isBlank()) ? null : query.trim().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            if (q != null) {
                String title = String.valueOf(r.get("title")).toLowerCase(Locale.ROOT);
                String desc = String.valueOf(r.get("description")).toLowerCase(Locale.ROOT);
                if (!title.contains(q) && !desc.contains(q)) continue;
            }
            int lc = toInt(r.get("lessonCount"));
            int cc = toInt(r.get("completedCount"));
            int pct = lc == 0 ? 0 : (int) Math.round((cc * 100.0) / lc);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", r.get("id").toString());
            item.put("slug", r.get("slug"));
            item.put("trackNumber", r.get("trackNumber"));
            item.put("title", r.get("title"));
            item.put("description", r.get("description"));
            item.put("trackType", r.get("trackType"));
            item.put("difficulty", r.get("difficulty"));
            item.put("icon", r.get("icon"));
            item.put("estimatedHours", r.get("estimatedHours"));
            item.put("prerequisites", r.get("prerequisites"));
            item.put("lessonCount", lc);
            item.put("questionCount", toInt(r.get("questionCount")));
            item.put("completedCount", cc);
            item.put("progressPct", pct);
            item.put("enrolled", toInt(r.get("enrolledCount")) > 0);
            item.put("examPassed", toInt(r.get("examPassedCount")) > 0);
            item.put("certificateEligible", lc > 0 && cc >= lc && toInt(r.get("examPassedCount")) > 0);
            result.add(item);
        }
        return result;
    }

    public Map<String, Object> getTrackDetail(UUID userId, String slug) {
        List<Map<String, Object>> tracks = jdbc.queryForList("""
                SELECT id, slug, track_number AS "trackNumber", title, description,
                       track_type AS "trackType", difficulty, icon,
                       estimated_hours AS "estimatedHours", objectives_json AS "objectivesJson",
                       prerequisites, content_version AS "contentVersion"
                FROM learning_tracks WHERE slug = ?
                """, slug);
        if (tracks.isEmpty()) {
            throw new TradeXException("Learning track not found: " + slug, HttpStatus.NOT_FOUND, "TRACK_NOT_FOUND");
        }
        Map<String, Object> t = tracks.get(0);
        UUID trackId = (UUID) t.get("id");

        List<Map<String, Object>> lessonRows = jdbc.queryForList("""
                SELECT l.id, l.slug, l.module_group AS "moduleGroup", l.title, l.difficulty,
                       l.duration_min AS "durationMin", l.sort_order AS "sortOrder", l.summary,
                       l.related_feature AS "relatedFeature", l.related_route AS "relatedRoute",
                       COALESCE(p.status, 'NOT_STARTED') AS "status",
                       COALESCE(p.progress_pct, 0) AS "progressPct",
                       COALESCE(p.exercise_completed, FALSE) AS "exerciseCompleted",
                       (SELECT COUNT(*) FROM learning_bookmarks b WHERE b.lesson_id = l.id AND b.user_id = ?) AS "bookmarkedCount",
                       (SELECT COUNT(*) FROM learning_quiz_questions q WHERE q.lesson_id = l.id) AS "quizCount",
                       (SELECT COUNT(*) FROM learning_sources s WHERE s.lesson_id = l.id) AS "sourceCount"
                FROM learning_lessons l
                LEFT JOIN learning_lesson_progress p ON p.lesson_id = l.id AND p.user_id = ?
                WHERE l.track_id = ?
                ORDER BY l.sort_order ASC
                """, userId, userId, trackId);

        int completedCount = 0;
        int totalDurationMin = 0;
        List<Map<String, Object>> lessons = new ArrayList<>();
        Map<String, List<Map<String, Object>>> modulesMap = new LinkedHashMap<>();
        for (Map<String, Object> lr : lessonRows) {
            boolean done = "COMPLETED".equals(lr.get("status"));
            if (done) completedCount++;
            totalDurationMin += toInt(lr.get("durationMin"));
            Map<String, Object> lessonItem = new LinkedHashMap<>();
            lessonItem.put("id", lr.get("id").toString());
            lessonItem.put("slug", lr.get("slug"));
            lessonItem.put("moduleGroup", lr.get("moduleGroup"));
            lessonItem.put("title", lr.get("title"));
            lessonItem.put("difficulty", lr.get("difficulty"));
            lessonItem.put("durationMin", toInt(lr.get("durationMin")));
            lessonItem.put("summary", lr.get("summary"));
            lessonItem.put("relatedFeature", lr.get("relatedFeature"));
            lessonItem.put("relatedRoute", lr.get("relatedRoute"));
            lessonItem.put("status", lr.get("status"));
            lessonItem.put("progressPct", toInt(lr.get("progressPct")));
            lessonItem.put("exerciseCompleted", Boolean.TRUE.equals(lr.get("exerciseCompleted")));
            lessonItem.put("bookmarked", toInt(lr.get("bookmarkedCount")) > 0);
            lessonItem.put("quizCount", toInt(lr.get("quizCount")));
            lessonItem.put("sourceCount", toInt(lr.get("sourceCount")));
            lessons.add(lessonItem);
            modulesMap.computeIfAbsent(String.valueOf(lr.get("moduleGroup")), k -> new ArrayList<>()).add(lessonItem);
        }

        List<Map<String, Object>> modules = new ArrayList<>();
        for (Map.Entry<String, List<Map<String, Object>>> entry : modulesMap.entrySet()) {
            Map<String, Object> mod = new LinkedHashMap<>();
            mod.put("name", entry.getKey());
            mod.put("lessons", entry.getValue());
            modules.add(mod);
        }

        boolean enrolled = count("SELECT COUNT(*) FROM learning_enrollments WHERE user_id = ? AND track_id = ?",
                userId, trackId) > 0;
        boolean examPassed = count(
                "SELECT COUNT(*) FROM learning_quiz_attempts WHERE user_id = ? AND track_id = ? AND attempt_type = 'TRACK_EXAM' AND passed = TRUE",
                userId, trackId) > 0;
        int questionCount = count("SELECT COUNT(*) FROM learning_quiz_questions WHERE track_id = ?", trackId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", trackId.toString());
        out.put("slug", t.get("slug"));
        out.put("trackNumber", t.get("trackNumber"));
        out.put("title", t.get("title"));
        out.put("description", t.get("description"));
        out.put("trackType", t.get("trackType"));
        out.put("difficulty", t.get("difficulty"));
        out.put("icon", t.get("icon"));
        out.put("estimatedHours", t.get("estimatedHours"));
        out.put("totalDurationMin", totalDurationMin);
        out.put("objectives", readJsonList(String.valueOf(t.get("objectivesJson"))));
        out.put("prerequisites", t.get("prerequisites"));
        out.put("contentVersion", t.get("contentVersion"));
        out.put("enrolled", enrolled);
        out.put("examPassed", examPassed);
        out.put("questionCount", questionCount);
        out.put("lessonCount", lessons.size());
        out.put("completedCount", completedCount);
        out.put("progressPct", lessons.isEmpty() ? 0 : (int) Math.round((completedCount * 100.0) / lessons.size()));
        out.put("certificateEligible", !lessons.isEmpty() && completedCount >= lessons.size() && examPassed);
        out.put("modules", modules);
        out.put("lessons", lessons);
        return out;
    }

    @Transactional
    public Map<String, Object> enrollTrack(UUID userId, String slug) {
        UUID trackId = findTrackId(slug);
        int exists = count("SELECT COUNT(*) FROM learning_enrollments WHERE user_id = ? AND track_id = ?",
                userId, trackId);
        if (exists == 0) {
            jdbc.update("INSERT INTO learning_enrollments (id, user_id, track_id) VALUES (?, ?, ?)",
                    UUID.randomUUID(), userId, trackId);
        }
        return Map.of("trackSlug", slug, "enrolled", true);
    }

    public List<Map<String, Object>> searchLessons(UUID userId, String query, String difficulty,
                                                   String trackSlug, Boolean bookmarked) {
        StringBuilder sql = new StringBuilder("""
                SELECT l.slug, l.title, l.module_group AS "moduleGroup", l.difficulty,
                       l.duration_min AS "durationMin", l.summary,
                       l.related_feature AS "relatedFeature", l.related_route AS "relatedRoute",
                       t.slug AS "trackSlug", t.title AS "trackTitle", t.track_type AS "trackType",
                       COALESCE(p.status, 'NOT_STARTED') AS "status",
                       (SELECT COUNT(*) FROM learning_bookmarks b WHERE b.lesson_id = l.id AND b.user_id = ?) AS "bookmarkedCount"
                FROM learning_lessons l
                JOIN learning_tracks t ON t.id = l.track_id
                LEFT JOIN learning_lesson_progress p ON p.lesson_id = l.id AND p.user_id = ?
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        params.add(userId);
        params.add(userId);
        if (difficulty != null && !difficulty.isBlank() && !difficulty.equalsIgnoreCase("ALL")) {
            sql.append(" AND UPPER(l.difficulty) = ?");
            params.add(difficulty.trim().toUpperCase(Locale.ROOT));
        }
        if (trackSlug != null && !trackSlug.isBlank()) {
            sql.append(" AND t.slug = ?");
            params.add(trackSlug.trim());
        }
        sql.append(" ORDER BY t.sort_order ASC, l.sort_order ASC");

        List<Map<String, Object>> rows = jdbc.queryForList(sql.toString(), params.toArray());
        String q = (query == null || query.isBlank()) ? null : query.trim().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            boolean isBookmarked = toInt(r.get("bookmarkedCount")) > 0;
            if (Boolean.TRUE.equals(bookmarked) && !isBookmarked) continue;
            if (q != null) {
                String haystack = (r.get("title") + " " + r.get("summary") + " " +
                        r.get("moduleGroup") + " " + r.get("trackTitle")).toLowerCase(Locale.ROOT);
                if (!haystack.contains(q)) continue;
            }
            Map<String, Object> item = new LinkedHashMap<>(r);
            item.remove("bookmarkedCount");
            item.put("bookmarked", isBookmarked);
            out.add(item);
        }
        return out;
    }

    public Map<String, Object> getLessonDetail(UUID userId, String slug) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT l.id, l.track_id AS "trackId", l.slug, l.module_group AS "moduleGroup",
                       l.title, l.difficulty, l.duration_min AS "durationMin", l.sort_order AS "sortOrder",
                       l.summary, l.introduction, l.objectives_json AS "objectivesJson",
                       l.explanation_md AS "explanationMd", l.key_terms_json AS "keyTermsJson",
                       l.examples_md AS "examplesMd", l.formulas_md AS "formulasMd",
                       l.common_mistakes_json AS "commonMistakesJson", l.risk_warnings_json AS "riskWarningsJson",
                       l.exercise_md AS "exerciseMd", l.related_feature AS "relatedFeature",
                       l.related_route AS "relatedRoute", l.effective_date AS "effectiveDate",
                       l.prerequisites, l.content_version AS "contentVersion",
                       t.slug AS "trackSlug", t.title AS "trackTitle", t.track_type AS "trackType"
                FROM learning_lessons l
                JOIN learning_tracks t ON t.id = l.track_id
                WHERE l.slug = ?
                """, slug);
        if (rows.isEmpty()) {
            throw new TradeXException("Lesson not found: " + slug, HttpStatus.NOT_FOUND, "LESSON_NOT_FOUND");
        }
        Map<String, Object> l = rows.get(0);
        UUID lessonId = (UUID) l.get("id");
        UUID trackId = (UUID) l.get("trackId");

        List<Map<String, Object>> sources = jdbc.queryForList("""
                SELECT authority, title, url, accessed_date AS "accessedDate"
                FROM learning_sources WHERE lesson_id = ? ORDER BY sort_order ASC
                """, lessonId);

        // Strictly omit correct_answer_json and explanation before submission!
        List<Map<String, Object>> quizRows = jdbc.queryForList("""
                SELECT id, question_type AS "type", prompt, options_json AS "optionsJson", difficulty
                FROM learning_quiz_questions WHERE lesson_id = ? ORDER BY sort_order ASC
                """, lessonId);
        List<Map<String, Object>> quiz = new ArrayList<>();
        for (Map<String, Object> q : quizRows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", q.get("id").toString());
            item.put("type", q.get("type"));
            item.put("prompt", q.get("prompt"));
            item.put("options", readJsonList(String.valueOf(q.get("optionsJson"))));
            item.put("difficulty", q.get("difficulty"));
            quiz.add(item);
        }

        // Sibling navigation
        List<Map<String, Object>> siblings = jdbc.queryForList(
                "SELECT slug, title FROM learning_lessons WHERE track_id = ? ORDER BY sort_order ASC", trackId);
        Map<String, String> prev = null;
        Map<String, String> next = null;
        for (int i = 0; i < siblings.size(); i++) {
            if (slug.equals(siblings.get(i).get("slug"))) {
                if (i > 0) prev = Map.of("slug", String.valueOf(siblings.get(i - 1).get("slug")),
                        "title", String.valueOf(siblings.get(i - 1).get("title")));
                if (i + 1 < siblings.size()) next = Map.of("slug", String.valueOf(siblings.get(i + 1).get("slug")),
                        "title", String.valueOf(siblings.get(i + 1).get("title")));
                break;
            }
        }

        // User-scoped state
        List<Map<String, Object>> progRows = jdbc.queryForList("""
                SELECT status, progress_pct AS "progressPct", exercise_completed AS "exerciseCompleted",
                       completed_at AS "completedAt"
                FROM learning_lesson_progress WHERE user_id = ? AND lesson_id = ?
                """, userId, lessonId);
        String status = progRows.isEmpty() ? "NOT_STARTED" : String.valueOf(progRows.get(0).get("status"));
        int progressPct = progRows.isEmpty() ? 0 : toInt(progRows.get(0).get("progressPct"));
        boolean exerciseCompleted = !progRows.isEmpty() && Boolean.TRUE.equals(progRows.get(0).get("exerciseCompleted"));
        boolean bookmarked = count("SELECT COUNT(*) FROM learning_bookmarks WHERE user_id = ? AND lesson_id = ?",
                userId, lessonId) > 0;
        List<String> noteRows = jdbc.queryForList(
                "SELECT content FROM learning_notes WHERE user_id = ? AND lesson_id = ?", String.class, userId, lessonId);
        String note = noteRows.isEmpty() ? "" : noteRows.get(0);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", lessonId.toString());
        out.put("slug", l.get("slug"));
        out.put("trackSlug", l.get("trackSlug"));
        out.put("trackTitle", l.get("trackTitle"));
        out.put("trackType", l.get("trackType"));
        out.put("moduleGroup", l.get("moduleGroup"));
        out.put("title", l.get("title"));
        out.put("difficulty", l.get("difficulty"));
        out.put("durationMin", toInt(l.get("durationMin")));
        out.put("summary", l.get("summary"));
        out.put("introduction", l.get("introduction"));
        out.put("objectives", readJsonList(String.valueOf(l.get("objectivesJson"))));
        out.put("explanationMd", l.get("explanationMd"));
        out.put("keyTerms", readJsonAny(String.valueOf(l.get("keyTermsJson"))));
        out.put("examplesMd", l.get("examplesMd"));
        out.put("formulasMd", l.get("formulasMd"));
        out.put("commonMistakes", readJsonList(String.valueOf(l.get("commonMistakesJson"))));
        out.put("riskWarnings", readJsonList(String.valueOf(l.get("riskWarningsJson"))));
        out.put("exerciseMd", l.get("exerciseMd"));
        out.put("relatedFeature", l.get("relatedFeature"));
        out.put("relatedRoute", l.get("relatedRoute"));
        out.put("effectiveDate", l.get("effectiveDate"));
        out.put("prerequisites", l.get("prerequisites"));
        out.put("contentVersion", l.get("contentVersion"));
        out.put("sources", sources);
        out.put("quiz", quiz);
        out.put("prevLesson", prev);
        out.put("nextLesson", next);
        out.put("status", status);
        out.put("progressPct", progressPct);
        out.put("exerciseCompleted", exerciseCompleted);
        out.put("bookmarked", bookmarked);
        out.put("note", note);
        return out;
    }

    @Transactional
    public Map<String, Object> updateLessonProgress(UUID userId, String slug, int progressPct, Boolean exerciseCompleted) {
        Map<String, Object> lesson = findLessonMeta(slug);
        UUID lessonId = (UUID) lesson.get("id");
        UUID trackId = (UUID) lesson.get("trackId");
        int clampedPct = Math.min(100, Math.max(0, progressPct));
        String status = clampedPct >= 100 ? "COMPLETED" : (clampedPct > 0 ? "IN_PROGRESS" : "NOT_STARTED");
        Timestamp now = Timestamp.from(Instant.now());

        // Auto-enroll track
        if (count("SELECT COUNT(*) FROM learning_enrollments WHERE user_id = ? AND track_id = ?", userId, trackId) == 0) {
            jdbc.update("INSERT INTO learning_enrollments (id, user_id, track_id) VALUES (?, ?, ?)",
                    UUID.randomUUID(), userId, trackId);
        }

        int exists = count("SELECT COUNT(*) FROM learning_lesson_progress WHERE user_id = ? AND lesson_id = ?",
                userId, lessonId);
        if (exists > 0) {
            if (exerciseCompleted != null) {
                jdbc.update("""
                        UPDATE learning_lesson_progress
                        SET status=?, progress_pct=?, exercise_completed=?,
                            completed_at=CASE WHEN ? = 'COMPLETED' AND completed_at IS NULL THEN ? ELSE completed_at END,
                            updated_at=?
                        WHERE user_id=? AND lesson_id=?
                        """, status, clampedPct, exerciseCompleted, status, now, now, userId, lessonId);
            } else {
                jdbc.update("""
                        UPDATE learning_lesson_progress
                        SET status=?, progress_pct=?,
                            completed_at=CASE WHEN ? = 'COMPLETED' AND completed_at IS NULL THEN ? ELSE completed_at END,
                            updated_at=?
                        WHERE user_id=? AND lesson_id=?
                        """, status, clampedPct, status, now, now, userId, lessonId);
            }
        } else {
            jdbc.update("""
                    INSERT INTO learning_lesson_progress
                    (id, user_id, lesson_id, status, progress_pct, exercise_completed, completed_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, UUID.randomUUID(), userId, lessonId, status, clampedPct,
                    Boolean.TRUE.equals(exerciseCompleted), "COMPLETED".equals(status) ? now : null, now);
        }

        checkAndAwardAchievements(userId, trackId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("lessonSlug", slug);
        out.put("status", status);
        out.put("progressPct", clampedPct);
        out.put("exerciseCompleted", Boolean.TRUE.equals(exerciseCompleted));
        return out;
    }

    @Transactional
    public Map<String, Object> toggleBookmark(UUID userId, String slug) {
        UUID lessonId = (UUID) findLessonMeta(slug).get("id");
        int exists = count("SELECT COUNT(*) FROM learning_bookmarks WHERE user_id = ? AND lesson_id = ?",
                userId, lessonId);
        boolean nowBookmarked;
        if (exists > 0) {
            jdbc.update("DELETE FROM learning_bookmarks WHERE user_id = ? AND lesson_id = ?", userId, lessonId);
            nowBookmarked = false;
        } else {
            jdbc.update("INSERT INTO learning_bookmarks (id, user_id, lesson_id) VALUES (?, ?, ?)",
                    UUID.randomUUID(), userId, lessonId);
            nowBookmarked = true;
        }
        return Map.of("lessonSlug", slug, "bookmarked", nowBookmarked);
    }

    @Transactional
    public Map<String, Object> saveNote(UUID userId, String slug, String content) {
        if (content != null && content.length() > 10000) {
            throw new TradeXException("Note must be 10,000 characters or fewer.", HttpStatus.BAD_REQUEST, "NOTE_TOO_LONG");
        }
        UUID lessonId = (UUID) findLessonMeta(slug).get("id");
        String safe = content == null ? "" : content;
        int exists = count("SELECT COUNT(*) FROM learning_notes WHERE user_id = ? AND lesson_id = ?",
                userId, lessonId);
        Timestamp now = Timestamp.from(Instant.now());
        if (exists > 0) {
            jdbc.update("UPDATE learning_notes SET content=?, updated_at=? WHERE user_id=? AND lesson_id=?",
                    safe, now, userId, lessonId);
        } else {
            jdbc.update("INSERT INTO learning_notes (id, user_id, lesson_id, content, updated_at) VALUES (?, ?, ?, ?, ?)",
                    UUID.randomUUID(), userId, lessonId, safe, now);
        }
        return Map.of("lessonSlug", slug, "content", safe, "updatedAt", now.toInstant().toString());
    }

    public Map<String, Object> getTrackExam(String trackSlug, int maxQuestions) {
        UUID trackId = findTrackId(trackSlug);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, question_type AS "type", prompt, options_json AS "optionsJson", difficulty
                FROM learning_quiz_questions WHERE track_id = ?
                """, trackId);
        Collections.shuffle(rows);
        int limit = Math.min(Math.max(1, maxQuestions), Math.min(10, rows.size()));
        List<Map<String, Object>> questions = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            Map<String, Object> q = rows.get(i);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", q.get("id").toString());
            item.put("type", q.get("type"));
            item.put("prompt", q.get("prompt"));
            item.put("options", readJsonList(String.valueOf(q.get("optionsJson"))));
            item.put("difficulty", q.get("difficulty"));
            questions.add(item);
        }
        return Map.of("trackSlug", trackSlug, "totalQuestions", questions.size(), "questions", questions,
                "passThresholdPct", PASS_THRESHOLD_PCT);
    }

    @Transactional
    public Map<String, Object> submitQuiz(UUID userId, String attemptType, String trackSlug,
                                          String lessonSlug, Map<String, Object> answers) {
        if (answers == null || answers.isEmpty()) {
            throw new TradeXException("Please answer at least one question before submitting.", HttpStatus.BAD_REQUEST, "EMPTY_ANSWERS");
        }
        UUID trackId = findTrackId(trackSlug);
        UUID lessonId = (lessonSlug != null && !lessonSlug.isBlank()) ? (UUID) findLessonMeta(lessonSlug).get("id") : null;
        String safeAttemptType = "TRACK_EXAM".equalsIgnoreCase(attemptType) ? "TRACK_EXAM" : "LESSON";

        List<Map<String, Object>> qRows;
        if ("LESSON".equals(safeAttemptType) && lessonId != null) {
            qRows = jdbc.queryForList("""
                    SELECT id, question_type AS "type", prompt, options_json AS "optionsJson",
                           correct_answer_json AS "correctAnswerJson", explanation
                    FROM learning_quiz_questions WHERE lesson_id = ? ORDER BY sort_order ASC
                    """, lessonId);
        } else {
            qRows = jdbc.queryForList("""
                    SELECT id, question_type AS "type", prompt, options_json AS "optionsJson",
                           correct_answer_json AS "correctAnswerJson", explanation
                    FROM learning_quiz_questions WHERE track_id = ?
                    """, trackId);
            // Filter strictly to the questions answered in this randomized exam attempt
            qRows = qRows.stream()
                    .filter(r -> answers.containsKey(r.get("id").toString()))
                    .toList();
        }
        if (qRows.isEmpty()) {
            throw new TradeXException("No matching quiz questions found.", HttpStatus.BAD_REQUEST, "NO_QUESTIONS");
        }

        int correctCount = 0;
        List<Map<String, Object>> results = new ArrayList<>();
        for (Map<String, Object> q : qRows) {
            String qId = q.get("id").toString();
            String type = String.valueOf(q.get("type"));
            Object userAnswer = answers.get(qId);
            Object correctObj = readJsonAny(String.valueOf(q.get("correctAnswerJson")));
            boolean isCorrect = evaluateAnswer(type, userAnswer, correctObj);
            if (isCorrect) correctCount++;

            Map<String, Object> r = new LinkedHashMap<>();
            r.put("questionId", qId);
            r.put("prompt", q.get("prompt"));
            r.put("type", type);
            r.put("userAnswer", userAnswer);
            r.put("correctAnswer", correctObj);
            r.put("correct", isCorrect);
            r.put("explanation", q.get("explanation"));
            results.add(r);
        }

        int total = qRows.size();
        BigDecimal scorePct = BigDecimal.valueOf(correctCount)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        boolean passed = scorePct.intValue() >= PASS_THRESHOLD_PCT;

        String answersJson = writeJson(answers);
        UUID attemptId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO learning_quiz_attempts
                (id, user_id, track_id, lesson_id, attempt_type, total_questions, correct_count,
                 score_pct, passed, answers_json)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, attemptId, userId, trackId, lessonId, safeAttemptType,
                total, correctCount, scorePct, passed, answersJson);

        checkAndAwardAchievements(userId, trackId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("attemptId", attemptId.toString());
        out.put("attemptType", safeAttemptType);
        out.put("trackSlug", trackSlug);
        out.put("lessonSlug", lessonSlug);
        out.put("totalQuestions", total);
        out.put("correctCount", correctCount);
        out.put("scorePct", scorePct);
        out.put("passed", passed);
        out.put("passThresholdPct", PASS_THRESHOLD_PCT);
        out.put("results", results);
        return out;
    }

    public List<Map<String, Object>> getQuizHistory(UUID userId) {
        return jdbc.queryForList("""
                SELECT qa.id, qa.attempt_type AS "attemptType", t.slug AS "trackSlug", t.title AS "trackTitle",
                       l.slug AS "lessonSlug", l.title AS "lessonTitle",
                       qa.total_questions AS "totalQuestions", qa.correct_count AS "correctCount",
                       qa.score_pct AS "scorePct", qa.passed, qa.submitted_at AS "submittedAt"
                FROM learning_quiz_attempts qa
                JOIN learning_tracks t ON t.id = qa.track_id
                LEFT JOIN learning_lessons l ON l.id = qa.lesson_id
                WHERE qa.user_id = ?
                ORDER BY qa.submitted_at DESC
                LIMIT 50
                """, userId);
    }

    public Map<String, Object> getDashboard(UUID userId) {
        List<Map<String, Object>> trackProgress = listTracks(userId, "ALL", "ALL", null);
        List<Map<String, Object>> bookmarks = searchLessons(userId, null, null, null, true);
        List<Map<String, Object>> notes = jdbc.queryForList("""
                SELECT l.slug AS "lessonSlug", l.title AS "lessonTitle", t.slug AS "trackSlug",
                       t.title AS "trackTitle", n.content, n.updated_at AS "updatedAt"
                FROM learning_notes n
                JOIN learning_lessons l ON l.id = n.lesson_id
                JOIN learning_tracks t ON t.id = l.track_id
                WHERE n.user_id = ? AND LENGTH(TRIM(n.content)) > 0
                ORDER BY n.updated_at DESC
                """, userId);
        List<Map<String, Object>> weakTopics = jdbc.queryForList("""
                SELECT t.slug AS "trackSlug", t.title AS "trackTitle",
                       COUNT(*) AS "attempts",
                       ROUND(AVG(qa.score_pct), 1) AS "avgScorePct"
                FROM learning_quiz_attempts qa
                JOIN learning_tracks t ON t.id = qa.track_id
                WHERE qa.user_id = ?
                GROUP BY t.slug, t.title
                HAVING AVG(qa.score_pct) < 75
                ORDER BY AVG(qa.score_pct) ASC
                LIMIT 5
                """, userId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("overview", getOverview(userId));
        out.put("trackProgress", trackProgress);
        out.put("weakTopics", weakTopics);
        out.put("bookmarks", bookmarks);
        out.put("notes", notes);
        out.put("quizHistory", getQuizHistory(userId));
        return out;
    }

    public Map<String, Object> getCertificate(UUID userId, String trackSlug) {
        Map<String, Object> detail = getTrackDetail(userId, trackSlug);
        boolean eligible = Boolean.TRUE.equals(detail.get("certificateEligible"));
        if (!eligible) {
            throw new TradeXException(
                    "Complete all lessons in this track and pass the Track Exam (>=70%) to unlock your TradeX Educational Certificate.",
                    HttpStatus.BAD_REQUEST, "CERTIFICATE_NOT_EARNED");
        }
        List<String> names = jdbc.queryForList("SELECT full_name FROM users WHERE id = ?", String.class, userId);
        String learnerName = names.isEmpty() ? "TradeX Learner" : names.get(0);
        Map<String, Object> cert = new LinkedHashMap<>();
        cert.put("certificateId", "TX-EDU-" + UUID.nameUUIDFromBytes((userId + ":" + trackSlug).getBytes())
                .toString().substring(0, 8).toUpperCase(Locale.ROOT));
        cert.put("learnerName", learnerName);
        cert.put("trackTitle", detail.get("title"));
        cert.put("trackSlug", trackSlug);
        cert.put("lessonCount", detail.get("lessonCount"));
        cert.put("issuedDate", LocalDate.now(ZoneOffset.UTC).toString());
        cert.put("disclaimer",
                "This is a TradeX educational completion certificate for personal learning only. " +
                "It is NOT a government-recognized, SEBI-approved, or NISM certification.");
        return cert;
    }

    private List<Map<String, Object>> getRecommendedTracks(UUID userId) {
        List<String> goalsRows = jdbc.queryForList(
                "SELECT learning_goals FROM learning_preferences WHERE user_id = ?", String.class, userId);
        String goals = goalsRows.isEmpty() || goalsRows.get(0) == null ? "" : goalsRows.get(0).toLowerCase(Locale.ROOT);
        List<Map<String, Object>> all = listTracks(userId, "ALL", "ALL", null);
        List<Map<String, Object>> scored = new ArrayList<>();
        for (Map<String, Object> t : all) {
            String hay = (t.get("title") + " " + t.get("description")).toLowerCase(Locale.ROOT);
            int score = 0;
            if (!goals.isEmpty()) {
                for (String token : goals.split("[,;/\\s]+")) {
                    if (token.length() >= 4 && hay.contains(token)) score += 2;
                }
            }
            if (toInt(t.get("progressPct")) == 0 && "BEGINNER".equalsIgnoreCase(String.valueOf(t.get("difficulty")))) {
                score += 1;
            }
            if (toInt(t.get("progressPct")) < 100 && score > 0) {
                scored.add(t);
            }
        }
        if (scored.isEmpty()) {
            for (Map<String, Object> t : all) {
                if (toInt(t.get("progressPct")) < 100) scored.add(t);
                if (scored.size() >= 4) break;
            }
        }
        return scored.subList(0, Math.min(4, scored.size()));
    }

    private void checkAndAwardAchievements(UUID userId, UUID trackId) {
        int completed = count("SELECT COUNT(*) FROM learning_lesson_progress WHERE user_id = ? AND status = 'COMPLETED'", userId);
        if (completed >= 1) award(userId, "FIRST_LESSON", "First Step", "Completed your first TradeX Academy lesson.", null);
        if (completed >= 10) award(userId, "TEN_LESSONS", "Dedicated Learner", "Completed 10 lessons across the Academy.", null);
        if (completed >= 25) award(userId, "TWENTY_FIVE_LESSONS", "Market Scholar", "Completed 25 lessons in the TradeX Academy.", null);
        if (completed >= 50) award(userId, "FIFTY_LESSONS", "Halfway Master", "Completed 50 lessons across trading and finance.", null);

        int trackTotal = count("SELECT COUNT(*) FROM learning_lessons WHERE track_id = ?", trackId);
        int trackDone = count("""
                SELECT COUNT(*) FROM learning_lesson_progress p
                JOIN learning_lessons l ON l.id = p.lesson_id
                WHERE p.user_id = ? AND l.track_id = ? AND p.status = 'COMPLETED'
                """, userId, trackId);
        if (trackTotal > 0 && trackDone >= trackTotal) {
            List<String> titles = jdbc.queryForList("SELECT title FROM learning_tracks WHERE id = ?", String.class, trackId);
            String tTitle = titles.isEmpty() ? "Track" : titles.get(0);
            award(userId, "TRACK_DONE_" + trackId.toString().substring(0, 8),
                    "Completed: " + tTitle, "Finished every lesson in " + tTitle + ".", trackId);
        }

        int passedQuizzes = count("SELECT COUNT(*) FROM learning_quiz_attempts WHERE user_id = ? AND passed = TRUE", userId);
        if (passedQuizzes >= 1) award(userId, "FIRST_QUIZ_PASS", "Quiz Ready", "Passed your first TradeX Academy quiz (>=70%).", null);
        if (passedQuizzes >= 10) award(userId, "TEN_QUIZ_PASS", "Sharp Analyst", "Passed 10 quizzes in the TradeX Academy.", null);
    }

    private void award(UUID userId, String code, String title, String description, UUID trackId) {
        if (count("SELECT COUNT(*) FROM learning_achievements WHERE user_id = ? AND code = ?", userId, code) == 0) {
            jdbc.update("""
                    INSERT INTO learning_achievements (id, user_id, code, title, description, track_id)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, UUID.randomUUID(), userId, code, title, description, trackId);
        }
    }

    private int computeStreakDays(UUID userId) {
        List<java.sql.Date> dates = jdbc.queryForList("""
                SELECT DISTINCT CAST(updated_at AS DATE) AS d
                FROM learning_lesson_progress WHERE user_id = ?
                ORDER BY d DESC LIMIT 30
                """, java.sql.Date.class, userId);
        if (dates.isEmpty()) return 0;
        LocalDate expected = LocalDate.now(ZoneOffset.UTC);
        int streak = 0;
        for (java.sql.Date d : dates) {
            LocalDate day = d.toLocalDate();
            if (streak == 0 && (day.equals(expected) || day.equals(expected.minusDays(1)))) {
                streak = 1;
                expected = day.minusDays(1);
            } else if (day.equals(expected)) {
                streak++;
                expected = day.minusDays(1);
            } else {
                break;
            }
        }
        return streak;
    }

    private boolean evaluateAnswer(String type, Object userAnswer, Object correctAnswer) {
        if (userAnswer == null || correctAnswer == null) return false;
        if ("NUMERICAL".equalsIgnoreCase(type)) {
            try {
                double u = Double.parseDouble(String.valueOf(userAnswer).trim().replace(",", "").replace("₹", "").replace("%", ""));
                double c = Double.parseDouble(String.valueOf(correctAnswer).trim());
                double tolerance = Math.max(0.05, Math.abs(c) * 0.02);
                return Math.abs(u - c) <= tolerance;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        if ("MULTI_SELECT".equalsIgnoreCase(type)) {
            Set<String> uSet = toNormalizedSet(userAnswer);
            Set<String> cSet = toNormalizedSet(correctAnswer);
            return !cSet.isEmpty() && uSet.equals(cSet);
        }
        return String.valueOf(userAnswer).trim().equalsIgnoreCase(String.valueOf(correctAnswer).trim());
    }

    private Set<String> toNormalizedSet(Object o) {
        Set<String> out = new HashSet<>();
        if (o instanceof Collection<?> col) {
            for (Object item : col) out.add(String.valueOf(item).trim().toLowerCase(Locale.ROOT));
        } else {
            out.add(String.valueOf(o).trim().toLowerCase(Locale.ROOT));
        }
        return out;
    }

    private UUID findTrackId(String slug) {
        List<UUID> ids = jdbc.queryForList("SELECT id FROM learning_tracks WHERE slug = ?", UUID.class, slug);
        if (ids.isEmpty()) {
            throw new TradeXException("Learning track not found: " + slug, HttpStatus.NOT_FOUND, "TRACK_NOT_FOUND");
        }
        return ids.get(0);
    }

    private Map<String, Object> findLessonMeta(String slug) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, track_id AS \"trackId\" FROM learning_lessons WHERE slug = ?", slug);
        if (rows.isEmpty()) {
            throw new TradeXException("Lesson not found: " + slug, HttpStatus.NOT_FOUND, "LESSON_NOT_FOUND");
        }
        return rows.get(0);
    }

    private int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    private int toInt(Object v) {
        if (v == null) return 0;
        if (v instanceof Number n) return n.intValue();
        return Integer.parseInt(v.toString());
    }

    private List<String> readJsonList(String json) {
        try {
            if (json == null || json.isBlank()) return List.of();
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private Object readJsonAny(String json) {
        try {
            if (json == null || json.isBlank()) return List.of();
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            return json;
        }
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }
}
