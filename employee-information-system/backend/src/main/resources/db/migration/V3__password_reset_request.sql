-- Flyway V3: Admin-verified one-time password reset request table

CREATE TABLE IF NOT EXISTS password_reset_request (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(23) NOT NULL,
    contact_info VARCHAR(254) NOT NULL DEFAULT '',
    reason VARCHAR(255) NOT NULL DEFAULT '',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    token_hash VARCHAR(255) NOT NULL DEFAULT '',
    expires_at TIMESTAMP NULL,
    reviewed_by VARCHAR(23) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMP NULL,
    PRIMARY KEY (id),
    KEY idx_pwd_reset_user_status (username, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
