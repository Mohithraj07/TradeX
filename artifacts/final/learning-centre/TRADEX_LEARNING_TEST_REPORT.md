# TradeX Learning Academy — Automated Test Report

**Latest Verification Date:** 2027-01-01 (post-pre-merge fixes)

## Current Test Run Results (2027-01-01)
- **Backend Maven tests (`mvn -o test`):** **`23 / 23 PASS`** (`0 failures, 0 errors, 0 skipped`)
  - `TradeXBackendIntegrationTest`: `17 / 17 PASS`
  - `LearningAcademyIntegrationTest`: `6 / 6 PASS`:
    - `seedingIsIdempotentAndLoadsAll20TracksAnd76Lessons` (20 tracks, 76 lessons, 168 quiz questions, 157 sources)
    - `lessonDetailHidesCorrectAnswersAndGradesQuizCorrectly`
    - `progressBookmarksNotesAndHistoryAreStrictlyUserIsolated`
    - `taxLessonsReflectApril2026SttAndIncomeTaxAct2025`
    - `reseedingRemovesObsoleteUrlHashedSourcesAndPreservesUserProgress`
    - `controllerRejectsMalformedProgressPctAndInvalidAnswersWithBadRequest`
- **Frontend Vitest tests (`npm test`):** **`21 / 21 PASS`**
- **Production Build (`npm run build`):** **`PASS`** (`tsc -b && vite build`)
- **Curriculum JSON validation:** **`VALIDATION_PASS`** (`20` tracks, `49` modules, `76` lessons, `157` sources, `168` questions, `0` errors)

## Historical Baseline Runs
- **2026-12-27 (v1 initial):** Backend `20 / 20 PASS` (152 questions / 156 sources), Frontend `21 / 21 PASS`.
- **2027-01-01 (after audit fixes, before source-sync fix):** Backend `21 / 21 PASS` (168 questions / 157 sources), Frontend `21 / 21 PASS`.
