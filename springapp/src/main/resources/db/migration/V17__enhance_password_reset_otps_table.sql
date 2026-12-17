
ALTER TABLE password_reset_otps
    ADD COLUMN challenge_token VARCHAR(64) NULL,
    ADD COLUMN verified_at TIMESTAMP NULL,
    ADD COLUMN reset_token_hash VARCHAR(255) NULL,
    ADD COLUMN reset_token_expires_at TIMESTAMP NULL;

-- Backfill existing records before making challenge_token mandatory.
UPDATE password_reset_otps
SET challenge_token = UUID()
WHERE challenge_token IS NULL;

ALTER TABLE password_reset_otps
    MODIFY COLUMN challenge_token VARCHAR(64) NOT NULL,
    ADD CONSTRAINT uk_password_reset_challenge_token
        UNIQUE (challenge_token);
