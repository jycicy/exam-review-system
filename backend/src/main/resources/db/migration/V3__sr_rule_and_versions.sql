ALTER TABLE review_schedules ADD COLUMN ease_milli INT NOT NULL DEFAULT 2500;
ALTER TABLE review_schedules ADD COLUMN cycle_count INT NOT NULL DEFAULT 0;
ALTER TABLE review_schedules ADD COLUMN due_at DATETIME(3) NULL;
UPDATE review_schedules SET ease_milli = ROUND(ease_factor * 1000);
UPDATE review_schedules SET due_at = due_on WHERE due_at IS NULL AND status = 'ACTIVE';

ALTER TABLE review_attempts ADD COLUMN body_hash CHAR(64) NOT NULL DEFAULT '';
ALTER TABLE review_attempts ADD COLUMN hint_used TINYINT NOT NULL DEFAULT 0;
ALTER TABLE review_attempts ADD COLUMN question_version_id BIGINT NULL;
ALTER TABLE review_attempts ADD COLUMN due_at_after DATETIME(3) NULL;
ALTER TABLE review_attempts ADD COLUMN session_id BIGINT NULL;
UPDATE review_attempts SET due_at_after = due_on_after WHERE due_at_after IS NULL;

CREATE TABLE question_versions (
    id BIGINT NOT NULL PRIMARY KEY,
    question_id BIGINT NOT NULL,
    version_no INT NOT NULL,
    scene_id BIGINT NOT NULL,
    question_type VARCHAR(16) NOT NULL,
    stem TEXT NOT NULL,
    options_json LONGTEXT NOT NULL,
    standard_answer VARCHAR(64) NULL,
    answer_source VARCHAR(32) NULL,
    user_analysis TEXT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_qv_no UNIQUE (question_id, version_no),
    CONSTRAINT fk_qv_q FOREIGN KEY (question_id) REFERENCES questions (id)
);

CREATE TABLE practice_sessions (
    id BIGINT NOT NULL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    study_date DATE NOT NULL,
    timezone VARCHAR(64) NOT NULL,
    expires_at DATETIME(3) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_session_day UNIQUE (user_id, study_date),
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES users (id)
);

ALTER TABLE review_attempts ADD CONSTRAINT uk_attempt_day UNIQUE (user_id, question_id, learning_date);
