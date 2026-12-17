
-- 1. Client requests created by associates
CREATE TABLE client_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,

    client_id BIGINT NOT NULL,
    created_by BIGINT NOT NULL,

    title VARCHAR(200) NOT NULL,
    description VARCHAR(1000),

    reporting_month VARCHAR(7) NOT NULL,
    due_date TIMESTAMP(6) NOT NULL,

    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    review_note VARCHAR(1000),

    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    INDEX idx_client_requests_client (client_id),
    INDEX idx_client_requests_created_by (created_by),
    INDEX idx_client_requests_status (status),
    INDEX idx_client_requests_due_date (due_date),

    CONSTRAINT fk_client_requests_client
        FOREIGN KEY (client_id)
        REFERENCES clients(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_client_requests_created_by
        FOREIGN KEY (created_by)
        REFERENCES admin_users(id)
        ON DELETE RESTRICT
);


-- 2. Documents submitted against client requests
CREATE TABLE request_submissions (
    id BIGINT NOT NULL AUTO_INCREMENT,

    request_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,

    submission_note VARCHAR(500),

    submitted_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    INDEX idx_request_submissions_request (request_id),
    INDEX idx_request_submissions_document (document_id),

    CONSTRAINT fk_request_submissions_request
        FOREIGN KEY (request_id)
        REFERENCES client_requests(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_request_submissions_document
        FOREIGN KEY (document_id)
        REFERENCES documents(id)
        ON DELETE RESTRICT
);
