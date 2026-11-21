CREATE TABLE learning_scenes (
    id BIGINT NOT NULL PRIMARY KEY,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(64) NOT NULL,
    description VARCHAR(500) NOT NULL,
    enabled TINYINT NOT NULL DEFAULT 1,
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    CONSTRAINT uk_scene_code UNIQUE (code)
);

CREATE TABLE users (
    id BIGINT NOT NULL PRIMARY KEY,
    username VARCHAR(32) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(16) NOT NULL,
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Shanghai',
    scene_id BIGINT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    must_change_password TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT fk_users_scene FOREIGN KEY (scene_id) REFERENCES learning_scenes (id)
);

CREATE TABLE refresh_tokens (
    id BIGINT NOT NULL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash CHAR(64) NOT NULL,
    expires_at DATETIME(3) NOT NULL,
    revoked_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_refresh_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE access_denylist (
    jti CHAR(36) NOT NULL PRIMARY KEY,
    expires_at DATETIME(3) NOT NULL
);

CREATE TABLE knowledge_points (
    id BIGINT NOT NULL PRIMARY KEY,
    scene_id BIGINT NOT NULL,
    parent_id BIGINT NULL,
    name VARCHAR(80) NOT NULL,
    code VARCHAR(64) NOT NULL,
    description VARCHAR(500) NOT NULL DEFAULT '',
    enabled TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    CONSTRAINT uk_kp_scene_code UNIQUE (scene_id, code),
    CONSTRAINT fk_kp_scene FOREIGN KEY (scene_id) REFERENCES learning_scenes (id)
);

CREATE TABLE questions (
    id BIGINT NOT NULL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    scene_id BIGINT NOT NULL,
    source VARCHAR(16) NOT NULL,
    question_type VARCHAR(16) NOT NULL,
    stem TEXT NOT NULL,
    options_json LONGTEXT NOT NULL,
    standard_answer VARCHAR(64) NULL,
    answer_source VARCHAR(32) NULL,
    answer_evidence TEXT NULL,
    user_analysis TEXT NULL,
    status VARCHAR(32) NOT NULL,
    parse_note VARCHAR(500) NULL,
    demo_mark TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    CONSTRAINT fk_q_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_q_scene FOREIGN KEY (scene_id) REFERENCES learning_scenes (id)
);
CREATE INDEX idx_q_user_status ON questions (user_id, status);
CREATE INDEX idx_q_user_scene ON questions (user_id, scene_id);

CREATE TABLE question_attachments (
    id BIGINT NOT NULL PRIMARY KEY,
    question_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    original_name VARCHAR(200) NOT NULL,
    stored_path VARCHAR(500) NOT NULL,
    mime VARCHAR(64) NOT NULL,
    size_bytes BIGINT NOT NULL,
    sha256 CHAR(64) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_att_q FOREIGN KEY (question_id) REFERENCES questions (id)
);
CREATE INDEX idx_att_q ON question_attachments (question_id);

CREATE TABLE parse_tasks (
    id BIGINT NOT NULL PRIMARY KEY,
    question_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    error_code VARCHAR(64) NULL,
    error_message VARCHAR(500) NULL,
    result_json LONGTEXT NULL,
    next_run_at DATETIME(3) NOT NULL,
    started_at DATETIME(3) NULL,
    finished_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_parse_q FOREIGN KEY (question_id) REFERENCES questions (id)
);
CREATE INDEX idx_parse_status ON parse_tasks (status, next_run_at);

CREATE TABLE question_knowledge (
    question_id BIGINT NOT NULL,
    knowledge_point_id BIGINT NOT NULL,
    PRIMARY KEY (question_id, knowledge_point_id),
    CONSTRAINT fk_qk_q FOREIGN KEY (question_id) REFERENCES questions (id),
    CONSTRAINT fk_qk_kp FOREIGN KEY (knowledge_point_id) REFERENCES knowledge_points (id)
);

CREATE TABLE review_schedules (
    id BIGINT NOT NULL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    ease_factor DECIMAL(8, 3) NOT NULL,
    repetitions INT NOT NULL,
    interval_days INT NOT NULL,
    due_on DATE NOT NULL,
    lapses INT NOT NULL DEFAULT 0,
    consecutive_correct INT NOT NULL DEFAULT 0,
    status VARCHAR(16) NOT NULL,
    last_quality TINYINT NULL,
    last_reviewed_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    CONSTRAINT uk_sched_user_q UNIQUE (user_id, question_id),
    CONSTRAINT fk_sched_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_sched_q FOREIGN KEY (question_id) REFERENCES questions (id)
);
CREATE INDEX idx_sched_due ON review_schedules (user_id, status, due_on);

CREATE TABLE review_attempts (
    id BIGINT NOT NULL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    schedule_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    idempotency_key VARCHAR(80) NOT NULL,
    mode VARCHAR(16) NOT NULL,
    submitted_answer VARCHAR(64) NULL,
    self_rating VARCHAR(16) NULL,
    quality TINYINT NOT NULL,
    correct TINYINT NULL,
    learning_date DATE NOT NULL,
    ease_before DECIMAL(8, 3) NOT NULL,
    interval_before INT NOT NULL,
    reps_before INT NOT NULL,
    ease_after DECIMAL(8, 3) NOT NULL,
    interval_after INT NOT NULL,
    reps_after INT NOT NULL,
    due_on_after DATE NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_attempt_idem UNIQUE (user_id, idempotency_key),
    CONSTRAINT fk_attempt_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_attempt_sched FOREIGN KEY (schedule_id) REFERENCES review_schedules (id)
);
CREATE INDEX idx_attempt_user_date ON review_attempts (user_id, learning_date);

CREATE TABLE ai_explanations (
    id BIGINT NOT NULL PRIMARY KEY,
    question_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    mode VARCHAR(32) NOT NULL,
    provider VARCHAR(64) NOT NULL,
    retrieval_mode VARCHAR(32) NOT NULL,
    content TEXT NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_exp_q FOREIGN KEY (question_id) REFERENCES questions (id)
);
CREATE INDEX idx_exp_q ON ai_explanations (question_id, created_at);

CREATE TABLE explanation_citations (
    id BIGINT NOT NULL PRIMARY KEY,
    explanation_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    chunk_id BIGINT NOT NULL,
    chroma_id VARCHAR(80) NOT NULL,
    quote_text VARCHAR(500) NOT NULL,
    score DECIMAL(8, 4) NOT NULL,
    CONSTRAINT fk_cit_exp FOREIGN KEY (explanation_id) REFERENCES ai_explanations (id)
);

CREATE TABLE notifications (
    id BIGINT NOT NULL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    body VARCHAR(1000) NOT NULL,
    notice_type VARCHAR(32) NOT NULL,
    read_flag TINYINT NOT NULL DEFAULT 0,
    dedupe_key VARCHAR(120) NULL,
    related_type VARCHAR(32) NULL,
    related_id BIGINT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_notice_dedupe UNIQUE (dedupe_key),
    CONSTRAINT fk_notice_user FOREIGN KEY (user_id) REFERENCES users (id)
);
CREATE INDEX idx_notice_user ON notifications (user_id, read_flag, created_at);

CREATE TABLE audit_logs (
    id BIGINT NOT NULL PRIMARY KEY,
    actor_id BIGINT NULL,
    action VARCHAR(64) NOT NULL,
    target_type VARCHAR(32) NOT NULL,
    target_id BIGINT NULL,
    detail_text VARCHAR(500) NOT NULL,
    ip VARCHAR(64) NULL,
    created_at DATETIME(3) NOT NULL
);
CREATE INDEX idx_audit_created ON audit_logs (created_at);

CREATE TABLE bank_questions (
    id BIGINT NOT NULL PRIMARY KEY,
    scene_id BIGINT NOT NULL,
    question_type VARCHAR(16) NOT NULL,
    stem TEXT NOT NULL,
    options_json LONGTEXT NOT NULL,
    standard_answer VARCHAR(64) NOT NULL,
    analysis TEXT NULL,
    enabled TINYINT NOT NULL DEFAULT 1,
    created_by BIGINT NOT NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    CONSTRAINT fk_bank_scene FOREIGN KEY (scene_id) REFERENCES learning_scenes (id)
);
CREATE INDEX idx_bank_scene ON bank_questions (scene_id, enabled);

CREATE TABLE bank_question_knowledge (
    bank_question_id BIGINT NOT NULL,
    knowledge_point_id BIGINT NOT NULL,
    PRIMARY KEY (bank_question_id, knowledge_point_id),
    CONSTRAINT fk_bqk_bank FOREIGN KEY (bank_question_id) REFERENCES bank_questions (id),
    CONSTRAINT fk_bqk_kp FOREIGN KEY (knowledge_point_id) REFERENCES knowledge_points (id)
);

CREATE TABLE kb_documents (
    id BIGINT NOT NULL PRIMARY KEY,
    scene_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    original_name VARCHAR(200) NOT NULL,
    stored_path VARCHAR(500) NOT NULL,
    content_sha256 CHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL,
    authorized TINYINT NOT NULL DEFAULT 1,
    embedding_provider VARCHAR(64) NULL,
    chunk_count INT NOT NULL DEFAULT 0,
    error_message VARCHAR(500) NULL,
    created_by BIGINT NOT NULL,
    deleted_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    CONSTRAINT fk_doc_scene FOREIGN KEY (scene_id) REFERENCES learning_scenes (id)
);
CREATE INDEX idx_doc_scene ON kb_documents (scene_id, status);

CREATE TABLE kb_chunks (
    id BIGINT NOT NULL PRIMARY KEY,
    document_id BIGINT NOT NULL,
    chunk_index INT NOT NULL,
    chroma_id VARCHAR(80) NOT NULL,
    content TEXT NOT NULL,
    token_count INT NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_chunk_chroma UNIQUE (chroma_id),
    CONSTRAINT fk_chunk_doc FOREIGN KEY (document_id) REFERENCES kb_documents (id)
);
CREATE INDEX idx_chunk_doc ON kb_chunks (document_id);

CREATE TABLE index_tasks (
    id BIGINT NOT NULL PRIMARY KEY,
    document_id BIGINT NOT NULL,
    action VARCHAR(16) NOT NULL,
    status VARCHAR(16) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    error_code VARCHAR(64) NULL,
    error_message VARCHAR(500) NULL,
    next_run_at DATETIME(3) NOT NULL,
    started_at DATETIME(3) NULL,
    finished_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_index_doc FOREIGN KEY (document_id) REFERENCES kb_documents (id)
);
CREATE INDEX idx_index_status ON index_tasks (status, next_run_at);
