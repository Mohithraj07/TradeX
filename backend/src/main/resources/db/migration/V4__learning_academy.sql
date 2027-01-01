-- TradeX v1.2.0 — Comprehensive Trading & Financial Education Academy
-- Strictly additive migration. Preserves existing learning_modules and learning_progress tables and rows.

CREATE TABLE IF NOT EXISTS learning_tracks (
    id              UUID PRIMARY KEY,
    slug            VARCHAR(80)  NOT NULL UNIQUE,
    track_number    INTEGER      NOT NULL,
    title           VARCHAR(160) NOT NULL,
    description     TEXT         NOT NULL,
    track_type      VARCHAR(24)  NOT NULL DEFAULT 'CORE', -- CORE or SPECIAL
    difficulty      VARCHAR(24)  NOT NULL DEFAULT 'BEGINNER',
    icon            VARCHAR(40)  NOT NULL DEFAULT 'book',
    estimated_hours NUMERIC(5,1) NOT NULL DEFAULT 2.0,
    objectives_json TEXT         NOT NULL DEFAULT '[]',
    prerequisites   VARCHAR(255) NOT NULL DEFAULT 'None',
    sort_order      INTEGER      NOT NULL DEFAULT 0,
    content_version INTEGER      NOT NULL DEFAULT 1,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS learning_lessons (
    id                   UUID PRIMARY KEY,
    track_id             UUID         NOT NULL REFERENCES learning_tracks(id) ON DELETE CASCADE,
    slug                 VARCHAR(120) NOT NULL UNIQUE,
    module_group         VARCHAR(120) NOT NULL,
    title                VARCHAR(200) NOT NULL,
    difficulty           VARCHAR(24)  NOT NULL DEFAULT 'BEGINNER',
    duration_min         INTEGER      NOT NULL DEFAULT 10,
    sort_order           INTEGER      NOT NULL DEFAULT 0,
    summary              TEXT         NOT NULL,
    introduction         TEXT         NOT NULL,
    objectives_json      TEXT         NOT NULL DEFAULT '[]',
    explanation_md       TEXT         NOT NULL,
    key_terms_json       TEXT         NOT NULL DEFAULT '[]',
    examples_md          TEXT         NOT NULL,
    formulas_md          TEXT         NOT NULL DEFAULT '',
    common_mistakes_json TEXT         NOT NULL DEFAULT '[]',
    risk_warnings_json   TEXT         NOT NULL DEFAULT '[]',
    exercise_md          TEXT         NOT NULL,
    related_feature      VARCHAR(64)  NOT NULL DEFAULT 'MARKETS',
    related_route        VARCHAR(120) NOT NULL DEFAULT '/markets',
    effective_date       VARCHAR(40),
    prerequisites        VARCHAR(255) NOT NULL DEFAULT 'None',
    content_version      INTEGER      NOT NULL DEFAULT 1,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_learning_lessons_track ON learning_lessons(track_id, sort_order);
CREATE INDEX IF NOT EXISTS idx_learning_lessons_difficulty ON learning_lessons(difficulty);

CREATE TABLE IF NOT EXISTS learning_sources (
    id            UUID PRIMARY KEY,
    lesson_id     UUID         NOT NULL REFERENCES learning_lessons(id) ON DELETE CASCADE,
    authority     VARCHAR(80)  NOT NULL,
    title         VARCHAR(200) NOT NULL,
    url           VARCHAR(400) NOT NULL,
    accessed_date VARCHAR(20)  NOT NULL,
    sort_order    INTEGER      NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_learning_sources_lesson ON learning_sources(lesson_id);

CREATE TABLE IF NOT EXISTS learning_quiz_questions (
    id                  UUID PRIMARY KEY,
    lesson_id           UUID         NOT NULL REFERENCES learning_lessons(id) ON DELETE CASCADE,
    track_id            UUID         NOT NULL REFERENCES learning_tracks(id) ON DELETE CASCADE,
    question_type       VARCHAR(24)  NOT NULL DEFAULT 'MCQ', -- MCQ, MULTI_SELECT, NUMERICAL, SCENARIO
    prompt              TEXT         NOT NULL,
    options_json        TEXT         NOT NULL DEFAULT '[]',
    correct_answer_json TEXT         NOT NULL,
    explanation         TEXT         NOT NULL,
    difficulty          VARCHAR(24)  NOT NULL DEFAULT 'BEGINNER',
    sort_order          INTEGER      NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_learning_quiz_lesson ON learning_quiz_questions(lesson_id);
CREATE INDEX IF NOT EXISTS idx_learning_quiz_track ON learning_quiz_questions(track_id);

CREATE TABLE IF NOT EXISTS learning_enrollments (
    id          UUID PRIMARY KEY,
    user_id     UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    track_id    UUID        NOT NULL REFERENCES learning_tracks(id) ON DELETE CASCADE,
    enrolled_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, track_id)
);
CREATE INDEX IF NOT EXISTS idx_learning_enroll_user ON learning_enrollments(user_id);

CREATE TABLE IF NOT EXISTS learning_lesson_progress (
    id                 UUID PRIMARY KEY,
    user_id            UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    lesson_id          UUID        NOT NULL REFERENCES learning_lessons(id) ON DELETE CASCADE,
    status             VARCHAR(24) NOT NULL DEFAULT 'NOT_STARTED',
    progress_pct       INTEGER     NOT NULL DEFAULT 0,
    exercise_completed BOOLEAN     NOT NULL DEFAULT FALSE,
    completed_at       TIMESTAMPTZ,
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, lesson_id)
);
CREATE INDEX IF NOT EXISTS idx_learning_lp_user ON learning_lesson_progress(user_id);

CREATE TABLE IF NOT EXISTS learning_bookmarks (
    id         UUID PRIMARY KEY,
    user_id    UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    lesson_id  UUID        NOT NULL REFERENCES learning_lessons(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, lesson_id)
);
CREATE INDEX IF NOT EXISTS idx_learning_bm_user ON learning_bookmarks(user_id);

CREATE TABLE IF NOT EXISTS learning_notes (
    id         UUID PRIMARY KEY,
    user_id    UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    lesson_id  UUID        NOT NULL REFERENCES learning_lessons(id) ON DELETE CASCADE,
    content    TEXT        NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, lesson_id)
);
CREATE INDEX IF NOT EXISTS idx_learning_notes_user ON learning_notes(user_id);

CREATE TABLE IF NOT EXISTS learning_quiz_attempts (
    id              UUID PRIMARY KEY,
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    track_id        UUID         NOT NULL REFERENCES learning_tracks(id) ON DELETE CASCADE,
    lesson_id       UUID         REFERENCES learning_lessons(id) ON DELETE SET NULL,
    attempt_type    VARCHAR(24)  NOT NULL DEFAULT 'LESSON', -- LESSON or TRACK_EXAM
    total_questions INTEGER      NOT NULL,
    correct_count   INTEGER      NOT NULL,
    score_pct       NUMERIC(5,2) NOT NULL,
    passed          BOOLEAN      NOT NULL DEFAULT FALSE,
    answers_json    TEXT         NOT NULL DEFAULT '[]',
    submitted_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_learning_qa_user ON learning_quiz_attempts(user_id, submitted_at DESC);

CREATE TABLE IF NOT EXISTS learning_achievements (
    id          UUID PRIMARY KEY,
    user_id     UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    code        VARCHAR(80)  NOT NULL,
    title       VARCHAR(160) NOT NULL,
    description TEXT         NOT NULL,
    track_id    UUID         REFERENCES learning_tracks(id) ON DELETE SET NULL,
    earned_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, code)
);
CREATE INDEX IF NOT EXISTS idx_learning_ach_user ON learning_achievements(user_id);
