
-- =========================================================
-- V8: CLIENT QUESTIONS MODULE
-- =========================================================

-- 1. QUESTIONS
CREATE TABLE client_questions (
    id BIGINT NOT NULL AUTO_INCREMENT,

    client_id BIGINT NOT NULL,
    created_by BIGINT NULL,

    question_type VARCHAR(30) NOT NULL,

    transaction_name VARCHAR(200) NULL,
    transaction_date DATE NULL,
    amount DECIMAL(15, 2) NULL,
    account_name VARCHAR(150) NULL,

    question_text VARCHAR(1000) NOT NULL,

    status VARCHAR(40) NOT NULL DEFAULT 'NEEDS_CLIENT_ANSWER',

    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    INDEX idx_client_questions_client (client_id),
    INDEX idx_client_questions_created_by (created_by),
    INDEX idx_client_questions_status (status),
    INDEX idx_client_questions_type (question_type),

    CONSTRAINT fk_client_questions_client
        FOREIGN KEY (client_id)
        REFERENCES clients(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_client_questions_created_by
        FOREIGN KEY (created_by)
        REFERENCES admin_users(id)
        ON DELETE RESTRICT
);


-- 2. CLIENT ANSWERS
CREATE TABLE question_answers (
    id BIGINT NOT NULL AUTO_INCREMENT,

    question_id BIGINT NOT NULL,

    selected_answer VARCHAR(100) NOT NULL,
    additional_details VARCHAR(1000) NULL,

    answered_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    UNIQUE KEY uk_question_answers_question (question_id),

    CONSTRAINT fk_question_answers_question
        FOREIGN KEY (question_id)
        REFERENCES client_questions(id)
        ON DELETE RESTRICT
);


-- 3. QUESTION STATUS HISTORY
CREATE TABLE question_status_history (
    id BIGINT NOT NULL AUTO_INCREMENT,

    question_id BIGINT NOT NULL,

    old_status VARCHAR(40) NULL,
    new_status VARCHAR(40) NOT NULL,

    changed_by BIGINT NULL,
    changed_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    INDEX idx_question_status_history_question (question_id),

    CONSTRAINT fk_question_status_question
        FOREIGN KEY (question_id)
        REFERENCES client_questions(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_question_status_changed_by
        FOREIGN KEY (changed_by)
        REFERENCES admin_users(id)
        ON DELETE RESTRICT
);
