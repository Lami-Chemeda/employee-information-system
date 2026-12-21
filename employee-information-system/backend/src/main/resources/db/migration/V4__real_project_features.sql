-- Flyway V4: Real-world HR capabilities (Bank/TIN fields, Onboarding Checklists, Stored File metadata)

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_profile' AND column_name = 'bank_account');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE hr_profile ADD COLUMN bank_account VARCHAR(64) NOT NULL DEFAULT ''''',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_profile' AND column_name = 'tin_number');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE hr_profile ADD COLUMN tin_number VARCHAR(32) NOT NULL DEFAULT ''''',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS onboarding_task (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id INT NOT NULL,
    title VARCHAR(140) NOT NULL,
    category VARCHAR(32) NOT NULL DEFAULT 'HR',
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    due_date DATE NULL,
    completed_by VARCHAR(23) NULL,
    completed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_onboard_emp (employee_id),
    CONSTRAINT fk_onboard_emp FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
