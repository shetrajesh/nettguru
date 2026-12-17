CREATE TABLE client_notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,

    client_id BIGINT NOT NULL,

    notification_type VARCHAR(50) NOT NULL,

    title VARCHAR(200) NOT NULL,

    message VARCHAR(1000) NOT NULL,

    reference_type VARCHAR(50) NULL,

    reference_id BIGINT NULL,

    is_read BOOLEAN NOT NULL DEFAULT FALSE,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    read_at DATETIME NULL,

    PRIMARY KEY (id),

    CONSTRAINT fk_client_notifications_client
        FOREIGN KEY (client_id)
        REFERENCES clients(id)
        ON DELETE CASCADE,

    INDEX idx_client_notifications_client_created
        (client_id, created_at),

    INDEX idx_client_notifications_client_read
        (client_id, is_read, created_at)
);