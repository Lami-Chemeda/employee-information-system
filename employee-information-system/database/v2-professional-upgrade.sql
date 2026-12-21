-- Professional EIS v2 schema upgrade.
-- Run after database/schema.sql and database/hr-upgrade.sql.
-- Safe to re-run (uses IF NOT EXISTS and information_schema guards).

CREATE TABLE IF NOT EXISTS employeeinfo.schema_version (
    version VARCHAR(32) NOT NULL,
    applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS employeeinfo.department (
    id INT NOT NULL AUTO_INCREMENT,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(100) NOT NULL,
    location VARCHAR(100) NOT NULL DEFAULT '',
    budget DECIMAL(14, 2) NOT NULL DEFAULT 0.00,
    head_employee_id INT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_department_code (code),
    UNIQUE KEY uk_department_name (name),
    CONSTRAINT fk_department_head FOREIGN KEY (head_employee_id)
        REFERENCES employeeinfo.employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT IGNORE INTO employeeinfo.department (code, name, location, budget) VALUES
    ('ENG', 'Engineering', 'Main Office', 250000.00),
    ('HR', 'Human Resources', 'Main Office', 120000.00),
    ('FIN', 'Finance', 'Main Office', 150000.00),
    ('OPS', 'Operations', 'Main Office', 180000.00);

-- Employee columns: employee_code, date_of_birth, address, emergency contacts, contract_type, deleted_at
SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'employee' AND column_name = 'employee_code');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.employee ADD COLUMN employee_code VARCHAR(24) NULL AFTER id',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists = (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = 'employeeinfo' AND table_name = 'employee' AND index_name = 'uk_employee_code');
SET @sql = IF(@idx_exists = 0,
    'ALTER TABLE employeeinfo.employee ADD UNIQUE KEY uk_employee_code (employee_code)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'employee' AND column_name = 'date_of_birth');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.employee ADD COLUMN date_of_birth DATE NULL AFTER age',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'employee' AND column_name = 'address');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.employee ADD COLUMN address VARCHAR(200) NOT NULL DEFAULT '''' AFTER city',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'employee' AND column_name = 'emergency_contact_name');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.employee ADD COLUMN emergency_contact_name VARCHAR(100) NOT NULL DEFAULT ''''',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'employee' AND column_name = 'emergency_contact_phone');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.employee ADD COLUMN emergency_contact_phone VARCHAR(20) NOT NULL DEFAULT ''''',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'employee' AND column_name = 'contract_type');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.employee ADD COLUMN contract_type VARCHAR(24) NOT NULL DEFAULT ''FULL_TIME''',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'employee' AND column_name = 'deleted_at');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.employee ADD COLUMN deleted_at TIMESTAMP NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

UPDATE employeeinfo.employee
SET employee_code = CONCAT('EMP-', LPAD(id, 4, '0'))
WHERE employee_code IS NULL OR employee_code = '';

-- hr_profile enhancements
SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'hr_profile' AND column_name = 'department_id');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.hr_profile ADD COLUMN department_id INT NULL AFTER department',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @fk_exists = (SELECT COUNT(*) FROM information_schema.table_constraints
    WHERE table_schema = 'employeeinfo' AND table_name = 'hr_profile' AND constraint_name = 'fk_hr_profile_department');
SET @sql = IF(@fk_exists = 0,
    'ALTER TABLE employeeinfo.hr_profile ADD CONSTRAINT fk_hr_profile_department FOREIGN KEY (department_id) REFERENCES employeeinfo.department (id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'hr_profile' AND column_name = 'probation_end_date');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.hr_profile ADD COLUMN probation_end_date DATE NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'hr_profile' AND column_name = 'termination_date');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.hr_profile ADD COLUMN termination_date DATE NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'hr_profile' AND column_name = 'termination_reason');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.hr_profile ADD COLUMN termination_reason VARCHAR(255) NOT NULL DEFAULT ''''',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Backfill department rows from existing hr_profile.department text values
INSERT IGNORE INTO employeeinfo.department (code, name)
SELECT UPPER(LEFT(REPLACE(TRIM(department), ' ', '_'), 20)), TRIM(department)
FROM employeeinfo.hr_profile
WHERE department IS NOT NULL AND TRIM(department) <> '';

UPDATE employeeinfo.hr_profile p
JOIN employeeinfo.department d
  ON d.name COLLATE utf8mb4_general_ci = TRIM(p.department) COLLATE utf8mb4_general_ci
SET p.department_id = d.id
WHERE p.department_id IS NULL AND TRIM(p.department) <> '';

-- Leave policies and public holidays
CREATE TABLE IF NOT EXISTS employeeinfo.leave_type_policy (
    code VARCHAR(32) NOT NULL,
    display_name VARCHAR(60) NOT NULL,
    annual_quota INT NOT NULL,
    paid BOOLEAN NOT NULL DEFAULT TRUE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT IGNORE INTO employeeinfo.leave_type_policy (code, display_name, annual_quota, paid, active) VALUES
    ('ANNUAL', 'Annual Leave', 20, TRUE, TRUE),
    ('SICK', 'Sick Leave', 10, TRUE, TRUE),
    ('UNPAID', 'Unpaid Leave', 30, FALSE, TRUE),
    ('MATERNITY', 'Maternity Leave', 90, TRUE, TRUE),
    ('PATERNITY', 'Paternity Leave', 10, TRUE, TRUE),
    ('EMERGENCY', 'Emergency Leave', 5, TRUE, TRUE);

CREATE TABLE IF NOT EXISTS employeeinfo.holiday (
    holiday_date DATE NOT NULL,
    name VARCHAR(120) NOT NULL,
    PRIMARY KEY (holiday_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'leave_request' AND column_name = 'working_days');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.leave_request ADD COLUMN working_days INT NOT NULL DEFAULT 1 AFTER end_date',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'leave_request' AND column_name = 'decision_note');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.leave_request ADD COLUMN decision_note VARCHAR(300) NOT NULL DEFAULT ''''',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Work shifts & attendance metrics
CREATE TABLE IF NOT EXISTS employeeinfo.work_shift (
    id INT NOT NULL AUTO_INCREMENT,
    name VARCHAR(60) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    grace_minutes INT NOT NULL DEFAULT 15,
    standard_minutes INT NOT NULL DEFAULT 480,
    PRIMARY KEY (id),
    UNIQUE KEY uk_shift_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT IGNORE INTO employeeinfo.work_shift (id, name, start_time, end_time, grace_minutes, standard_minutes)
VALUES (1, 'Standard Day', '09:00:00', '17:00:00', 15, 480);

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'attendance' AND column_name = 'worked_minutes');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.attendance ADD COLUMN worked_minutes INT NOT NULL DEFAULT 0',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'attendance' AND column_name = 'overtime_minutes');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.attendance ADD COLUMN overtime_minutes INT NOT NULL DEFAULT 0',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'attendance' AND column_name = 'late_minutes');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.attendance ADD COLUMN late_minutes INT NOT NULL DEFAULT 0',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'attendance' AND column_name = 'status');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.attendance ADD COLUMN status VARCHAR(24) NOT NULL DEFAULT ''PRESENT''',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = 'employeeinfo' AND table_name = 'attendance' AND column_name = 'notes');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE employeeinfo.attendance ADD COLUMN notes VARCHAR(255) NOT NULL DEFAULT ''''',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Salary history
CREATE TABLE IF NOT EXISTS employeeinfo.salary_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id INT NOT NULL,
    previous_salary DECIMAL(12, 2) NOT NULL,
    new_salary DECIMAL(12, 2) NOT NULL,
    effective_date DATE NOT NULL,
    reason VARCHAR(255) NOT NULL,
    approved_by VARCHAR(23) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_salary_history_emp (employee_id, effective_date),
    CONSTRAINT fk_salary_history_emp FOREIGN KEY (employee_id)
        REFERENCES employeeinfo.employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Payroll runs & payslip entries
CREATE TABLE IF NOT EXISTS employeeinfo.payroll_run (
    id INT NOT NULL AUTO_INCREMENT,
    pay_year INT NOT NULL,
    pay_month INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    generated_by VARCHAR(23) NOT NULL,
    generated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finalized_by VARCHAR(23) NULL,
    finalized_at TIMESTAMP NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_payroll_period (pay_year, pay_month)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS employeeinfo.payroll_entry (
    id BIGINT NOT NULL AUTO_INCREMENT,
    run_id INT NOT NULL,
    employee_id INT NOT NULL,
    base_salary DECIMAL(12, 2) NOT NULL,
    allowances DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    overtime_hours DECIMAL(8, 2) NOT NULL DEFAULT 0.00,
    overtime_pay DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    unpaid_leave_days INT NOT NULL DEFAULT 0,
    unpaid_leave_deduction DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    tax_deduction DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    other_deductions DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    net_pay DECIMAL(12, 2) NOT NULL,
    notes VARCHAR(255) NOT NULL DEFAULT '',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payroll_run_emp (run_id, employee_id),
    CONSTRAINT fk_payroll_entry_run FOREIGN KEY (run_id)
        REFERENCES employeeinfo.payroll_run (id),
    CONSTRAINT fk_payroll_entry_emp FOREIGN KEY (employee_id)
        REFERENCES employeeinfo.employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Performance reviews
CREATE TABLE IF NOT EXISTS employeeinfo.performance_review (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id INT NOT NULL,
    reviewer_employee_id INT NULL,
    review_period VARCHAR(32) NOT NULL,
    rating INT NOT NULL,
    goals_summary VARCHAR(500) NOT NULL DEFAULT '',
    strengths VARCHAR(500) NOT NULL DEFAULT '',
    improvements VARCHAR(500) NOT NULL DEFAULT '',
    status VARCHAR(24) NOT NULL DEFAULT 'SUBMITTED',
    reviewed_by VARCHAR(23) NOT NULL,
    reviewed_at DATE NOT NULL,
    PRIMARY KEY (id),
    KEY idx_review_emp (employee_id, reviewed_at),
    CONSTRAINT fk_review_emp FOREIGN KEY (employee_id)
        REFERENCES employeeinfo.employee (id),
    CONSTRAINT fk_review_reviewer FOREIGN KEY (reviewer_employee_id)
        REFERENCES employeeinfo.employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Employee documents
CREATE TABLE IF NOT EXISTS employeeinfo.employee_document (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id INT NOT NULL,
    doc_type VARCHAR(40) NOT NULL,
    title VARCHAR(140) NOT NULL,
    file_path VARCHAR(500) NOT NULL DEFAULT '',
    issue_date DATE NULL,
    expiry_date DATE NULL,
    notes VARCHAR(300) NOT NULL DEFAULT '',
    uploaded_by VARCHAR(23) NOT NULL,
    uploaded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_doc_emp (employee_id),
    KEY idx_doc_expiry (expiry_date),
    CONSTRAINT fk_doc_emp FOREIGN KEY (employee_id)
        REFERENCES employeeinfo.employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Self-registration requests awaiting administrator verification & approval
CREATE TABLE IF NOT EXISTS employeeinfo.account_request (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(23) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    employee_code VARCHAR(24) NOT NULL DEFAULT '',
    full_name VARCHAR(80) NOT NULL,
    email VARCHAR(254) NOT NULL DEFAULT '',
    phone VARCHAR(20) NOT NULL DEFAULT '',
    requested_role VARCHAR(16) NOT NULL DEFAULT 'STAFF',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    employee_id INT NULL,
    decision_note VARCHAR(255) NOT NULL DEFAULT '',
    reviewed_by VARCHAR(23) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMP NULL,
    PRIMARY KEY (id),
    KEY idx_acc_req_user_status (username, status),
    CONSTRAINT fk_acc_req_emp FOREIGN KEY (employee_id)
        REFERENCES employeeinfo.employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT IGNORE INTO employeeinfo.schema_version (version) VALUES ('2.0.0');
