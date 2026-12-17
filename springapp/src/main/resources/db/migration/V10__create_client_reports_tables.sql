
CREATE TABLE client_reports (
    id BIGINT NOT NULL AUTO_INCREMENT,

    client_id BIGINT NOT NULL,

    report_name VARCHAR(200) NOT NULL,
    reporting_month VARCHAR(7) NOT NULL,
    description VARCHAR(1000),

    original_file_name VARCHAR(255) NOT NULL,
    storage_path VARCHAR(1000) NOT NULL,
    file_format VARCHAR(20) NOT NULL DEFAULT 'PDF',
    file_size_bytes BIGINT NOT NULL,
    page_count INT,

    status VARCHAR(40) NOT NULL DEFAULT 'DRAFT',

    uploaded_by BIGINT NOT NULL,
    uploaded_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    submitted_at TIMESTAMP(6),

    reviewed_by BIGINT,
    reviewed_at TIMESTAMP(6),
    review_note VARCHAR(1000),

    ready_at TIMESTAMP(6),
    expires_at TIMESTAMP(6),

    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT fk_client_reports_client
        FOREIGN KEY (client_id)
        REFERENCES clients(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_client_reports_uploader
        FOREIGN KEY (uploaded_by)
        REFERENCES team_members(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_client_reports_reviewer
        FOREIGN KEY (reviewed_by)
        REFERENCES team_members(id)
        ON DELETE RESTRICT,

    INDEX idx_client_reports_client_status
        (client_id, status),

    INDEX idx_client_reports_expiry
        (status, expires_at),

    INDEX idx_client_reports_uploader
        (uploaded_by),

    INDEX idx_client_reports_reviewer
        (reviewed_by)
);


CREATE TABLE report_download_history (
    id BIGINT NOT NULL AUTO_INCREMENT,

    report_id BIGINT NOT NULL,
    client_id BIGINT NOT NULL,
    downloaded_by BIGINT NOT NULL,

    downloaded_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT fk_report_download_report
        FOREIGN KEY (report_id)
        REFERENCES client_reports(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_report_download_client
        FOREIGN KEY (client_id)
        REFERENCES clients(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_report_download_user
        FOREIGN KEY (downloaded_by)
        REFERENCES admin_users(id)
        ON DELETE RESTRICT,

    INDEX idx_report_download_history_report
        (report_id, downloaded_at)
);
