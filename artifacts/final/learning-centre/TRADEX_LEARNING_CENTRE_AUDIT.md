# TradeX Learning Centre — Phase 1 Audit Report

**Audit Date:** 2026-12-27
**Branch:** `feature/comprehensive-learning-centre` (branched from `v1.1.0` / `577090dd26010474cacf1f8be062a392d9e2a3ba`)

## 1. Existing Architecture Found
- **Backend (`com.tradex.learning`):**
  - `LearningController.java` — exposed `GET /api/v1/learning/modules`, `GET /api/v1/learning/progress`, `POST /api/v1/learning/progress`.
  - `LearningModule.java` / `LearningModuleRepository.java` — mapped to `learning_modules`.
  - `LearningProgress.java` / `LearningProgressRepository.java` — mapped to `learning_progress`.
- **Database (`V1__initial_schema.sql` & `V2__seed_reference_data.sql`):**
  - `learning_modules`: contained **6 short single-paragraph seed rows** (`stock-market-basics`, `order-types-explained`, `risk-management-101`, `candlesticks-and-indicators`, `multi-currency-fx-impact`, `crypto-spot-markets`).
  - `learning_progress`: contained **2 user progress rows** (preserved untouched).
- **Onboarding Preferences (`com.tradex.profile.entity.LearningPreferences`):**
  - Stored `preferred_methods` and `learning_goals`, but were never read by the Learning Centre.
- **Frontend (`frontend/src/pages/LearningPage.tsx`):**
  - Single flat two-column list of 6 modules.
  - **Bug identified:** `useEffect` never loaded `GET /learning/progress`, so completion checkmarks vanished after browser refresh even though persisted in PostgreSQL.
  - Missing: learning tracks, modules, structured lessons, source references, quizzes, exams, bookmarks, study notes, search/filters, achievements, certificates, simulator assignments, and responsive dashboard.

## 2. Preservation Strategy
- Existing `learning_modules` (6 rows), `learning_progress` (2 rows), and all legacy `/modules` and `/progress` endpoints are preserved 100% intact.
- All new Academy tables are added via additive Flyway migration `V4__learning_academy.sql` (zero `DROP`, `TRUNCATE`, or `DELETE`).
