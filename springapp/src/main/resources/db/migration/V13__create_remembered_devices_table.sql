CREATE TABLE remembered_devices (
    id BIGINT NOT NULL AUTO_INCREMENT,
    client_id BIGINT NOT NULL,
    device_token_hash VARCHAR(255) NOT NULL,
    device_name VARCHAR(150),
    browser VARCHAR(100),
    operating_system VARCHAR(100),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at DATETIME NOT NULL,
    last_used_at DATETIME,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,

    PRIMARY KEY (id),

    CONSTRAINT fk_remembered_devices_client
        FOREIGN KEY (client_id) REFERENCES clients(id),

    CONSTRAINT uk_remembered_device_token
        UNIQUE (device_token_hash),

    INDEX idx_remembered_devices_client (client_id),
    INDEX idx_remembered_devices_expiry (expires_at)
);