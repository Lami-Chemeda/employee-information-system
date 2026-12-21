-- EIS v2.0 Blueprint Upgrade (v3 schema additions).
-- Safe to re-run after schema.sql, hr-upgrade.sql, and v2-professional-upgrade.sql.

-- 1. Employee photo path
SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'employee' AND column_name = 'photo_path');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.employee ADD COLUMN photo_path VARCHAR(500) NOT NULL DEFAULT ''''',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2. Department description
SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'department' AND column_name = 'description');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.department ADD COLUMN description VARCHAR(300) NOT NULL DEFAULT '''' AFTER name',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3. Work shift break_minutes and overnight flag
SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'work_shift' AND column_name = 'break_minutes');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.work_shift ADD COLUMN break_minutes INT NOT NULL DEFAULT 60 AFTER grace_minutes',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'work_shift' AND column_name = 'overnight');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.work_shift ADD COLUMN overnight BOOLEAN NOT NULL DEFAULT FALSE',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 4. Leave policy extras & leave balance transaction ledger
SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'leave_type_policy' AND column_name = 'carry_forward_max');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.leave_type_policy ADD COLUMN carry_forward_max INT NOT NULL DEFAULT 5',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'leave_type_policy' AND column_name = 'requires_document');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.leave_type_policy ADD COLUMN requires_document BOOLEAN NOT NULL DEFAULT FALSE',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

INSERT IGNORE INTO employeeinfo.leave_type_policy (code, display_name, annual_quota, paid, active, carry_forward_max, requires_document) VALUES
    ('MARRIAGE', 'Marriage Leave', 5, TRUE, TRUE, 0, FALSE),
    ('BEREAVEMENT', 'Bereavement Leave', 5, TRUE, TRUE, 0, FALSE);

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'leave_request' AND column_name = 'attachment_path');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.leave_request ADD COLUMN attachment_path VARCHAR(500) NOT NULL DEFAULT ''''',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS employeeinfo.leave_balance_tx (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id INT NOT NULL,
    leave_type VARCHAR(32) NOT NULL,
    leave_year INT NOT NULL,
    delta_days INT NOT NULL,
    tx_type VARCHAR(32) NOT NULL,
    note VARCHAR(255) NOT NULL DEFAULT '',
    created_by VARCHAR(23) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_lbt_emp_year (employee_id, leave_year),
    CONSTRAINT fk_lbt_emp FOREIGN KEY (employee_id)
        REFERENCES employeeinfo.employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 5. System settings & configurable tax brackets (e.g. Ethiopian income tax & pension policy)
CREATE TABLE IF NOT EXISTS employeeinfo.system_setting (
    setting_key VARCHAR(64) NOT NULL,
    setting_value VARCHAR(255) NOT NULL,
    description VARCHAR(255) NOT NULL DEFAULT '',
    updated_by VARCHAR(23) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (setting_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT IGNORE INTO employeeinfo.system_setting (setting_key, setting_value, description) VALUES
    ('organization_name', 'Employee Information System', 'Organization display name on reports and payslips'),
    ('currency_symbol', 'ETB', 'Currency code or symbol used on payroll and budgets'),
    ('timezone', 'Africa/Addis_Ababa', 'Configured display timezone'),
    ('working_days_per_month', '22', 'Working days divisor for unpaid leave deductions'),
    ('monthly_hours', '160', 'Standard monthly hours for hourly rate calculation'),
    ('overtime_multiplier', '1.50', 'Overtime hourly pay multiplier'),
    ('employee_pension_rate', '7.00', 'Employee pension contribution percentage'),
    ('employer_pension_rate', '11.00', 'Employer pension contribution percentage');

CREATE TABLE IF NOT EXISTS employeeinfo.tax_bracket (
    id INT NOT NULL AUTO_INCREMENT,
    min_income DECIMAL(12, 2) NOT NULL,
    max_income DECIMAL(12, 2) NULL,
    rate_percent DECIMAL(5, 2) NOT NULL,
    deduction_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO employeeinfo.tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 0.00, 600.00, 0.00, 0.00, TRUE FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM employeeinfo.tax_bracket);

INSERT INTO employeeinfo.tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 600.01, 1650.00, 10.00, 60.00, TRUE FROM DUAL
WHERE (SELECT COUNT(*) FROM employeeinfo.tax_bracket) = 1;

INSERT INTO employeeinfo.tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 1650.01, 3200.00, 15.00, 142.50, TRUE FROM DUAL
WHERE (SELECT COUNT(*) FROM employeeinfo.tax_bracket) = 2;

INSERT INTO employeeinfo.tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 3200.01, 5250.00, 20.00, 302.50, TRUE FROM DUAL
WHERE (SELECT COUNT(*) FROM employeeinfo.tax_bracket) = 3;

INSERT INTO employeeinfo.tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 5250.01, 7800.00, 25.00, 565.00, TRUE FROM DUAL
WHERE (SELECT COUNT(*) FROM employeeinfo.tax_bracket) = 4;

INSERT INTO employeeinfo.tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 7800.01, 10900.00, 30.00, 955.00, TRUE FROM DUAL
WHERE (SELECT COUNT(*) FROM employeeinfo.tax_bracket) = 5;

INSERT INTO employeeinfo.tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 10900.01, NULL, 35.00, 1500.00, TRUE FROM DUAL
WHERE (SELECT COUNT(*) FROM employeeinfo.tax_bracket) = 6;

-- 6. Payroll entry enhancements (bonuses, gross_pay, pension)
SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'payroll_entry' AND column_name = 'bonuses');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.payroll_entry ADD COLUMN bonuses DECIMAL(12, 2) NOT NULL DEFAULT 0.00 AFTER allowances',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'payroll_entry' AND column_name = 'gross_pay');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.payroll_entry ADD COLUMN gross_pay DECIMAL(12, 2) NOT NULL DEFAULT 0.00 AFTER unpaid_leave_deduction',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'payroll_entry' AND column_name = 'employee_pension');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.payroll_entry ADD COLUMN employee_pension DECIMAL(12, 2) NOT NULL DEFAULT 0.00 AFTER tax_deduction',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'payroll_entry' AND column_name = 'employer_pension');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.payroll_entry ADD COLUMN employer_pension DECIMAL(12, 2) NOT NULL DEFAULT 0.00 AFTER employee_pension',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 7. Performance review structured criteria scores
SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'performance_review' AND column_name = 'quality_score');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.performance_review ADD COLUMN quality_score INT NOT NULL DEFAULT 3, ADD COLUMN productivity_score INT NOT NULL DEFAULT 3, ADD COLUMN teamwork_score INT NOT NULL DEFAULT 3, ADD COLUMN communication_score INT NOT NULL DEFAULT 3, ADD COLUMN punctuality_score INT NOT NULL DEFAULT 3',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 8. Notifications & Announcements
CREATE TABLE IF NOT EXISTS employeeinfo.notification (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_username VARCHAR(23) NOT NULL,
    category VARCHAR(24) NOT NULL DEFAULT 'INFO',
    title VARCHAR(140) NOT NULL,
    message VARCHAR(400) NOT NULL,
    target_view VARCHAR(40) NOT NULL DEFAULT '',
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_notif_user_read (recipient_username, is_read, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS employeeinfo.announcement (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(140) NOT NULL,
    body VARCHAR(1000) NOT NULL,
    audience_role VARCHAR(16) NOT NULL DEFAULT 'ALL',
    publish_date DATE NOT NULL,
    expiry_date DATE NULL,
    created_by VARCHAR(23) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_announce_dates (publish_date, expiry_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 9. Audit log enrichment (module, outcome, before/after details)
SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'audit_event' AND column_name = 'module');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.audit_event ADD COLUMN module VARCHAR(40) NOT NULL DEFAULT ''GENERAL'' AFTER action, ADD COLUMN outcome VARCHAR(20) NOT NULL DEFAULT ''SUCCESS'' AFTER target, ADD COLUMN details VARCHAR(500) NOT NULL DEFAULT '''' AFTER outcome',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

INSERT IGNORE INTO employeeinfo.schema_version (version) VALUES ('3.0.0');
