package com.tradex.learning;

import com.tradex.auth.dto.AuthResponse;
import com.tradex.auth.dto.RegisterRequest;
import com.tradex.auth.service.AuthService;
import com.tradex.common.exception.TradeXException;
import com.tradex.learning.controller.LearningController;
import com.tradex.learning.service.LearningAcademySeeder;
import com.tradex.learning.service.LearningAcademyService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class LearningAcademyIntegrationTest {

    @Autowired
    private LearningAcademySeeder seeder;

    @Autowired
    private LearningAcademyService academyService;

    @Autowired
    private AuthService authService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private LearningController learningController;

    private UUID registerTestUser(String prefix) {
        AuthResponse res = authService.register(new RegisterRequest(
                prefix + "_" + UUID.randomUUID() + "@tradex.local",
                prefix + "_" + UUID.randomUUID().toString().substring(0, 6),
                "SecurePass123!", "Academy Learner", new BigDecimal("5000000.00")
        ));
        entityManager.flush();
        return res.user().id();
    }

    @Test
    void seedingIsIdempotentAndLoadsAll20TracksAnd76Lessons() {
        int first = seeder.seedCurriculum();
        int second = seeder.seedCurriculum();
        assertThat(first).isEqualTo(76);
        assertThat(second).isEqualTo(76);

        UUID userId = registerTestUser("seed");
        Map<String, Object> overview = academyService.getOverview(userId);
        assertThat(overview.get("totalTracks")).isEqualTo(20);
        assertThat(overview.get("coreTracks")).isEqualTo(15);
        assertThat(overview.get("specialTracks")).isEqualTo(5);
        assertThat(overview.get("totalLessons")).isEqualTo(76);
        assertThat(overview.get("totalQuestions")).isEqualTo(168);
        assertThat(overview.get("totalSources")).isEqualTo(157);
    }

    @Test
    @SuppressWarnings("unchecked")
    void taxLessonsReflectApril2026SttAndIncomeTaxAct2025() {
        UUID userId = registerTestUser("tax");
        Map<String, Object> sttLesson = academyService.getLessonDetail(userId, "tax-stt-charges-records");
        assertThat(String.valueOf(sttLesson.get("effectiveDate"))).isEqualTo("2026-04-01");
        assertThat(String.valueOf(sttLesson.get("explanationMd"))).contains("0.05%").contains("0.15%");
        List<Map<String, Object>> sttQuiz = (List<Map<String, Object>>) sttLesson.get("quiz");
        assertThat(sttQuiz).hasSize(3);

        Map<String, Object> cgLesson = academyService.getLessonDetail(userId, "tax-capital-gains-india");
        assertThat(String.valueOf(cgLesson.get("effectiveDate"))).isEqualTo("2026-04-01");
        assertThat(String.valueOf(cgLesson.get("explanationMd"))).contains("Section 196").contains("Section 198");
    }

    @Test
    void reseedingRemovesObsoleteUrlHashedSourcesAndPreservesUserProgress() {
        UUID userId = registerTestUser("sync");
        academyService.updateLessonProgress(userId, "pf-understanding-money", 100, true);

        UUID lessonId = jdbcTemplate.queryForObject(
                "SELECT id FROM learning_lessons WHERE slug = ?", UUID.class, "ism-market-charges-overview");
        UUID staleSourceId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO learning_sources (id, lesson_id, authority, title, url, accessed_date, sort_order) VALUES (?, ?, ?, ?, ?, ?, ?)",
                staleSourceId, lessonId, "NSE Legacy", "Old 404 Page",
                "https://www.nseindia.com/investor/investor-education", "2026-12-27", 99);

        // Re-running seeder must eliminate the obsolete URL-hashed source and keep exact count 157
        seeder.seedCurriculum();
        Integer staleCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM learning_sources WHERE url = ?",
                Integer.class, "https://www.nseindia.com/investor/investor-education");
        Integer totalSources = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM learning_sources", Integer.class);
        assertThat(staleCount).isZero();
        assertThat(totalSources).isEqualTo(157);

        // User learning progress must remain completely intact
        Map<String, Object> lessonAfter = academyService.getLessonDetail(userId, "pf-understanding-money");
        assertThat(lessonAfter.get("status")).isEqualTo("COMPLETED");
        assertThat(lessonAfter.get("exerciseCompleted")).isEqualTo(true);
    }

    @Test
    void controllerRejectsMalformedProgressPctAndInvalidAnswersWithBadRequest() {
        assertThatThrownBy(() -> learningController.updateLessonProgress(
                "pf-understanding-money", Map.of("progressPct", "not-a-number")))
                .isInstanceOf(TradeXException.class)
                .extracting(e -> ((TradeXException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        assertThatThrownBy(() -> learningController.submitQuiz(
                Map.of("trackSlug", "personal-finance", "answers", List.of("bad-array"))))
                .isInstanceOf(TradeXException.class)
                .extracting(e -> ((TradeXException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @SuppressWarnings("unchecked")
    void lessonDetailHidesCorrectAnswersAndGradesQuizCorrectly() {
        UUID userId = registerTestUser("quiz");
        Map<String, Object> lesson = academyService.getLessonDetail(userId, "pf-understanding-money");
        List<Map<String, Object>> quiz = (List<Map<String, Object>>) lesson.get("quiz");
        assertThat(quiz).hasSize(2);
        for (Map<String, Object> q : quiz) {
            assertThat(q).doesNotContainKey("correctAnswer");
            assertThat(q).doesNotContainKey("explanation");
        }

        // Answer both correctly (MCQ: ₹10,000, NUMERICAL: 25)
        Map<String, Object> answers = new LinkedHashMap<>();
        answers.put(String.valueOf(quiz.get(0).get("id")), "₹10,000");
        answers.put(String.valueOf(quiz.get(1).get("id")), "25");

        Map<String, Object> graded = academyService.submitQuiz(
                userId, "LESSON", "personal-finance", "pf-understanding-money", answers);
        assertThat(graded.get("correctCount")).isEqualTo(2);
        assertThat(graded.get("passed")).isEqualTo(true);
    }

    @Test
    void progressBookmarksNotesAndHistoryAreStrictlyUserIsolated() {
        UUID userA = registerTestUser("la");
        UUID userB = registerTestUser("lb");

        academyService.updateLessonProgress(userA, "pf-understanding-money", 100, true);
        academyService.toggleBookmark(userA, "pf-understanding-money");
        academyService.saveNote(userA, "pf-understanding-money", "User A private study note");

        Map<String, Object> overviewA = academyService.getOverview(userA);
        Map<String, Object> overviewB = academyService.getOverview(userB);

        assertThat(overviewA.get("completedLessons")).isEqualTo(1);
        assertThat(overviewA.get("bookmarkedLessons")).isEqualTo(1);
        assertThat(overviewB.get("completedLessons")).isEqualTo(0);
        assertThat(overviewB.get("bookmarkedLessons")).isEqualTo(0);

        Map<String, Object> lessonB = academyService.getLessonDetail(userB, "pf-understanding-money");
        assertThat(lessonB.get("status")).isEqualTo("NOT_STARTED");
        assertThat(lessonB.get("bookmarked")).isEqualTo(false);
        assertThat(lessonB.get("note")).isEqualTo("");
    }
}
