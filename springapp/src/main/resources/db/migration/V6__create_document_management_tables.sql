CREATE TABLE upload_batches (
    id BIGINT NOT NULL AUTO_INCREMENT,
    client_id BIGINT NULL,

    client_name VARCHAR(200) NOT NULL,
    client_email VARCHAR(254) NOT NULL,

    reporting_month VARCHAR(7) NOT NULL,
    note_for_team VARCHAR(500),

    uploaded_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    INDEX idx_upload_batches_client_month (client_id, reporting_month),

    CONSTRAINT fk_upload_batches_client
        FOREIGN KEY (client_id)
        REFERENCES clients(id)
        ON DELETE SET NULL
);

-- 2. Individual documents
CREATE TABLE documents (
    id BIGINT NOT NULL AUTO_INCREMENT,
    upload_batch_id BIGINT NOT NULL,

    original_filename VARCHAR(255) NOT NULL,
    stored_filename VARCHAR(255) NOT NULL,

    document_type VARCHAR(50) NOT NULL,
    document_description VARCHAR(255),

    storage_path VARCHAR(1000) NOT NULL,

    file_size BIGINT NOT NULL,
    content_type VARCHAR(100) NOT NULL,

    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',

    uploaded_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    INDEX idx_documents_batch (upload_batch_id),
    INDEX idx_documents_status (status),

    CONSTRAINT fk_documents_batch
        FOREIGN KEY (upload_batch_id)
        REFERENCES upload_batches(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_document_type
        CHECK (
            document_type IN (
                'Bank Statement',
                'Sales Report',
                'Purchase Report',
                'Payroll',
                'Tax Document',
                'Other'
            )
        ),

    CONSTRAINT chk_document_description
        CHECK (
            document_type <> 'Other'
            OR (
                document_description IS NOT NULL
                AND TRIM(document_description) <> ''
            )
        ),

    CONSTRAINT chk_document_status
        CHECK (
            status IN (
                'PENDING',
                'IN_REVIEW',
                'APPROVED',
                'REJECTED'
            )
        )
);

-- 3. Document status history
CREATE TABLE document_status_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    document_id BIGINT NOT NULL,

    previous_status VARCHAR(30),
    new_status VARCHAR(30) NOT NULL,

    reviewer_id BIGINT NULL,
    reviewer_email VARCHAR(254),

    review_comment TEXT,
    rejection_reason TEXT,

    changed_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    INDEX idx_document_history (document_id, changed_at),

    CONSTRAINT fk_document_history_document
        FOREIGN KEY (document_id)
        REFERENCES documents(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_history_rejection_reason
        CHECK (
            new_status <> 'REJECTED'
            OR (
                rejection_reason IS NOT NULL
                AND TRIM(rejection_reason) <> ''
            )
        )
);