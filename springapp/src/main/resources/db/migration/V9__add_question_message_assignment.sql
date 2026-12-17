ALTER TABLE client_questions
    ADD COLUMN assigned_to BIGINT NULL,
    ADD COLUMN team_response VARCHAR(1000) NULL,
    ADD COLUMN responded_at TIMESTAMP(6) NULL,
    ADD CONSTRAINT fk_client_questions_assigned_to
        FOREIGN KEY (assigned_to)
        REFERENCES team_members(id)
        ON DELETE RESTRICT;