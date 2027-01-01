package com.tradex.learning.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.UUID;

/**
 * Idempotently seeds the TradeX Trading & Financial Education Academy curriculum
 * from classpath:learning/curriculum_v1.json on application startup.
 *
 * Uses deterministic UUIDs and ANSI SELECT/INSERT/UPDATE logic so repeated startups
 * never duplicate tracks, lessons, sources, or quiz questions, and work identically
 * on both PostgreSQL and H2 test databases.
 */
@Component
@Order(50)
public class LearningAcademySeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LearningAcademySeeder.class);
    private static final String CURRICULUM_PATH = "learning/curriculum_v1.json";

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public LearningAcademySeeder(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedCurriculum();
    }

    @Transactional
    public int seedCurriculum() {
        ensureH2SchemaFromMigration();
        ClassPathResource resource = new ClassPathResource(CURRICULUM_PATH);
        if (!resource.exists()) {
            log.warn("Learning Academy curriculum file not found at classpath:{}", CURRICULUM_PATH);
            return 0;
        }
        try (InputStream is = resource.getInputStream()) {
            JsonNode root = objectMapper.readTree(is);
            JsonNode tracks = root.path("tracks");
            if (!tracks.isArray()) {
                log.warn("Learning Academy curriculum JSON has no tracks array");
                return 0;
            }
            int trackCount = 0;
            int lessonCount = 0;
            int sourceCount = 0;
            int questionCount = 0;

            for (JsonNode t : tracks) {
                String trackSlug = t.path("slug").asText();
                UUID trackId = deterministicId("track:" + trackSlug);
                int trackNumber = t.path("trackNumber").asInt(trackCount + 1);
                String title = t.path("title").asText();
                String description = t.path("description").asText();
                String trackType = t.path("trackType").asText("CORE");
                String difficulty = t.path("difficulty").asText("BEGINNER");
                String icon = t.path("icon").asText("book");
                BigDecimal estimatedHours = new BigDecimal(t.path("estimatedHours").asText("2.0"));
                String objectivesJson = objectMapper.writeValueAsString(t.path("objectives"));
                String prerequisites = t.path("prerequisites").asText("None");
                int sortOrder = t.path("sortOrder").asInt(trackNumber);
                int contentVersion = t.path("contentVersion").asInt(1);

                upsertTrack(trackId, trackSlug, trackNumber, title, description, trackType,
                        difficulty, icon, estimatedHours, objectivesJson, prerequisites, sortOrder, contentVersion);
                trackCount++;

                JsonNode lessons = t.path("lessons");
                if (lessons.isArray()) {
                    int lOrder = 1;
                    for (JsonNode l : lessons) {
                        String lessonSlug = l.path("slug").asText();
                        UUID lessonId = deterministicId("lesson:" + lessonSlug);
                        upsertLesson(
                                lessonId,
                                trackId,
                                lessonSlug,
                                l.path("moduleGroup").asText("Core Concepts"),
                                l.path("title").asText(),
                                l.path("difficulty").asText(difficulty),
                                l.path("durationMin").asInt(10),
                                l.path("sortOrder").asInt(lOrder++),
                                l.path("summary").asText(),
                                l.path("introduction").asText(),
                                objectMapper.writeValueAsString(l.path("objectives")),
                                l.path("explanationMd").asText(),
                                objectMapper.writeValueAsString(l.path("keyTerms")),
                                l.path("examplesMd").asText(),
                                l.path("formulasMd").asText(""),
                                objectMapper.writeValueAsString(l.path("commonMistakes")),
                                objectMapper.writeValueAsString(l.path("riskWarnings")),
                                l.path("exerciseMd").asText(),
                                l.path("relatedFeature").asText("MARKETS"),
                                l.path("relatedRoute").asText("/markets"),
                                l.hasNonNull("effectiveDate") ? l.path("effectiveDate").asText() : null,
                                l.path("prerequisites").asText("None"),
                                l.path("contentVersion").asInt(1)
                        );
                        lessonCount++;

                        JsonNode sources = l.path("sources");
                        if (sources.isArray()) {
                            // Safe transactional replacement: no user-owned or other table holds a FK to learning_sources.
                            // This removes any legacy URL-hashed or obsolete source rows and preserves exact order.
                            jdbc.update("DELETE FROM learning_sources WHERE lesson_id = ?", lessonId);
                            int sOrder = 1;
                            for (JsonNode s : sources) {
                                String url = s.path("url").asText();
                                UUID sourceId = deterministicId("source:" + lessonSlug + ":" + sOrder);
                                jdbc.update("""
                                        INSERT INTO learning_sources (id, lesson_id, authority, title, url, accessed_date, sort_order)
                                        VALUES (?, ?, ?, ?, ?, ?, ?)
                                        """,
                                        sourceId,
                                        lessonId,
                                        s.path("authority").asText(),
                                        s.path("title").asText(),
                                        url,
                                        s.path("accessedDate").asText("2027-01-01"),
                                        sOrder++);
                                sourceCount++;
                            }
                        }

                        JsonNode questions = l.path("quiz");
                        if (questions.isArray()) {
                            int qOrder = 1;
                            for (JsonNode q : questions) {
                                UUID qId = deterministicId("quiz:" + lessonSlug + ":" + qOrder);
                                upsertQuestion(
                                        qId,
                                        lessonId,
                                        trackId,
                                        q.path("type").asText("MCQ"),
                                        q.path("prompt").asText(),
                                        objectMapper.writeValueAsString(q.path("options")),
                                        objectMapper.writeValueAsString(q.path("correctAnswer")),
                                        q.path("explanation").asText(),
                                        q.path("difficulty").asText(l.path("difficulty").asText(difficulty)),
                                        qOrder++
                                );
                                questionCount++;
                            }
                        }
                    }
                }
            }
            log.info("Learning Academy curriculum seeded idempotently: tracks={}, lessons={}, sources={}, questions={}",
                    trackCount, lessonCount, sourceCount, questionCount);
            return lessonCount;
        } catch (Exception e) {
            log.error("Failed to seed Learning Academy curriculum: {}", e.getMessage(), e);
            return 0;
        }
    }

    /**
     * When running under the H2 test profile (where Flyway is disabled), execute the
     * exact V4__learning_academy.sql migration DDL so tests match PostgreSQL with zero drift.
     * On PostgreSQL, Flyway owns all migrations and this method is a strict no-op.
     */
    private void ensureH2SchemaFromMigration() {
        try {
            javax.sql.DataSource ds = jdbc.getDataSource();
            if (ds == null) return;
            try (Connection c = ds.getConnection()) {
                String dbName = c.getMetaData().getDatabaseProductName();
                if (dbName == null || !dbName.toUpperCase().contains("H2")) {
                    return;
                }
            }
            ClassPathResource mig = new ClassPathResource("db/migration/V4__learning_academy.sql");
            if (!mig.exists()) return;
            String sql = new String(mig.getInputStream().readAllBytes(), StandardCharsets.UTF_8)
                    .replace("TIMESTAMPTZ", "TIMESTAMP WITH TIME ZONE");
            for (String stmt : sql.split(";")) {
                String trimmed = stmt.replaceAll("(?m)^--.*$", "").trim();
                if (!trimmed.isEmpty()) {
                    jdbc.execute(trimmed);
                }
            }
        } catch (Exception e) {
            log.warn("H2 schema bootstrap skipped: {}", e.getMessage());
        }
    }

    private UUID deterministicId(String key) {
        return UUID.nameUUIDFromBytes(("tradex-academy:" + key).getBytes(StandardCharsets.UTF_8));
    }

    private void upsertTrack(UUID id, String slug, int trackNumber, String title, String description,
                             String trackType, String difficulty, String icon, BigDecimal estimatedHours,
                             String objectivesJson, String prerequisites, int sortOrder, int contentVersion) {
        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM learning_tracks WHERE slug = ?", Integer.class, slug);
        if (exists != null && exists > 0) {
            jdbc.update("""
                    UPDATE learning_tracks
                    SET track_number=?, title=?, description=?, track_type=?, difficulty=?, icon=?,
                        estimated_hours=?, objectives_json=?, prerequisites=?, sort_order=?, content_version=?
                    WHERE slug=?
                    """,
                    trackNumber, title, description, trackType, difficulty, icon,
                    estimatedHours, objectivesJson, prerequisites, sortOrder, contentVersion, slug);
        } else {
            jdbc.update("""
                    INSERT INTO learning_tracks
                    (id, slug, track_number, title, description, track_type, difficulty, icon,
                     estimated_hours, objectives_json, prerequisites, sort_order, content_version)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, slug, trackNumber, title, description, trackType, difficulty, icon,
                    estimatedHours, objectivesJson, prerequisites, sortOrder, contentVersion);
        }
    }

    private void upsertLesson(UUID id, UUID trackId, String slug, String moduleGroup, String title,
                              String difficulty, int durationMin, int sortOrder, String summary,
                              String introduction, String objectivesJson, String explanationMd,
                              String keyTermsJson, String examplesMd, String formulasMd,
                              String commonMistakesJson, String riskWarningsJson, String exerciseMd,
                              String relatedFeature, String relatedRoute, String effectiveDate,
                              String prerequisites, int contentVersion) {
        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM learning_lessons WHERE slug = ?", Integer.class, slug);
        if (exists != null && exists > 0) {
            jdbc.update("""
                    UPDATE learning_lessons
                    SET track_id=?, module_group=?, title=?, difficulty=?, duration_min=?, sort_order=?,
                        summary=?, introduction=?, objectives_json=?, explanation_md=?, key_terms_json=?,
                        examples_md=?, formulas_md=?, common_mistakes_json=?, risk_warnings_json=?,
                        exercise_md=?, related_feature=?, related_route=?, effective_date=?,
                        prerequisites=?, content_version=?
                    WHERE slug=?
                    """,
                    trackId, moduleGroup, title, difficulty, durationMin, sortOrder,
                    summary, introduction, objectivesJson, explanationMd, keyTermsJson,
                    examplesMd, formulasMd, commonMistakesJson, riskWarningsJson,
                    exerciseMd, relatedFeature, relatedRoute, effectiveDate,
                    prerequisites, contentVersion, slug);
        } else {
            jdbc.update("""
                    INSERT INTO learning_lessons
                    (id, track_id, slug, module_group, title, difficulty, duration_min, sort_order,
                     summary, introduction, objectives_json, explanation_md, key_terms_json,
                     examples_md, formulas_md, common_mistakes_json, risk_warnings_json,
                     exercise_md, related_feature, related_route, effective_date, prerequisites, content_version)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, trackId, slug, moduleGroup, title, difficulty, durationMin, sortOrder,
                    summary, introduction, objectivesJson, explanationMd, keyTermsJson,
                    examplesMd, formulasMd, commonMistakesJson, riskWarningsJson,
                    exerciseMd, relatedFeature, relatedRoute, effectiveDate, prerequisites, contentVersion);
        }
    }

    private void upsertQuestion(UUID id, UUID lessonId, UUID trackId, String questionType,
                                String prompt, String optionsJson, String correctAnswerJson,
                                String explanation, String difficulty, int sortOrder) {
        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM learning_quiz_questions WHERE id = ?", Integer.class, id);
        if (exists != null && exists > 0) {
            jdbc.update("""
                    UPDATE learning_quiz_questions
                    SET lesson_id=?, track_id=?, question_type=?, prompt=?, options_json=?,
                        correct_answer_json=?, explanation=?, difficulty=?, sort_order=?
                    WHERE id=?
                    """, lessonId, trackId, questionType, prompt, optionsJson,
                    correctAnswerJson, explanation, difficulty, sortOrder, id);
        } else {
            jdbc.update("""
                    INSERT INTO learning_quiz_questions
                    (id, lesson_id, track_id, question_type, prompt, options_json,
                     correct_answer_json, explanation, difficulty, sort_order)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, id, lessonId, trackId, questionType, prompt, optionsJson,
                    correctAnswerJson, explanation, difficulty, sortOrder);
        }
    }
}
