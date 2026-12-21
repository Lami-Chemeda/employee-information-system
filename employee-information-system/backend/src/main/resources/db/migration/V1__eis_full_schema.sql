-- Flyway V1: Complete Employee Information System (EIS v2.0) Schema
-- Idempotent so both fresh MySQL servers and upgraded databases migrate cleanly.

CREATE TABLE IF NOT EXISTS department (
    id INT NOT NULL AUTO_INCREMENT,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(300) NOT NULL DEFAULT '',
    location VARCHAR(100) NOT NULL DEFAULT '',
    budget DECIMAL(14, 2) NOT NULL DEFAULT 0.00,
    head_employee_id INT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_department_code (code),
    UNIQUE KEY uk_department_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS employee (
    id INT NOT NULL AUTO_INCREMENT,
    employee_code VARCHAR(24) NULL,
    firstname VARCHAR(34) NOT NULL,
    lastname VARCHAR(34) NOT NULL,
    city VARCHAR(80) NOT NULL,
    address VARCHAR(200) NOT NULL DEFAULT '',
    phone VARCHAR(20) NOT NULL,
    salary DECIMAL(12, 2) NOT NULL,
    age INT NOT NULL,
    date_of_birth DATE NULL,
    sex VARCHAR(3) NOT NULL,
    contract_type VARCHAR(24) NOT NULL DEFAULT 'FULL_TIME',
    emergency_contact_name VARCHAR(100) NOT NULL DEFAULT '',
    emergency_contact_phone VARCHAR(20) NOT NULL DEFAULT '',
    photo_path VARCHAR(500) NOT NULL DEFAULT '',
    deleted_at TIMESTAMP NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_employee_code (employee_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS hr_user (
    username VARCHAR(23) NOT NULL,
    password_hash VARCHAR(255) NOT NULL DEFAULT '',
    role VARCHAR(16) NOT NULL,
    employee_id INT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (username),
    UNIQUE KEY uk_hr_user_employee (employee_id),
    CONSTRAINT fk_v1_hr_user_emp FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Ensure password_hash column exists if upgrading from Swing v2/v3 table
SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_user' AND column_name = 'password_hash');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE hr_user ADD COLUMN password_hash VARCHAR(255) NOT NULL DEFAULT '''' AFTER username',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS hr_profile (
    employee_id INT NOT NULL,
    job_title VARCHAR(100) NOT NULL DEFAULT '',
    department VARCHAR(100) NOT NULL DEFAULT '',
    department_id INT NULL,
    hire_date DATE NULL,
    probation_end_date DATE NULL,
    employment_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    email VARCHAR(254) NOT NULL DEFAULT '',
    manager_id INT NULL,
    termination_date DATE NULL,
    termination_reason VARCHAR(255) NOT NULL DEFAULT '',
    PRIMARY KEY (employee_id),
    CONSTRAINT fk_v1_profile_emp FOREIGN KEY (employee_id) REFERENCES employee (id),
    CONSTRAINT fk_v1_profile_dept FOREIGN KEY (department_id) REFERENCES department (id),
    CONSTRAINT fk_v1_profile_mgr FOREIGN KEY (manager_id) REFERENCES employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS account_request (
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
    KEY idx_v1_acc_req_user_status (username, status),
    CONSTRAINT fk_v1_acc_req_emp FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS leave_type_policy (
    code VARCHAR(32) NOT NULL,
    display_name VARCHAR(60) NOT NULL,
    annual_quota INT NOT NULL,
    carry_forward_max INT NOT NULL DEFAULT 5,
    paid BOOLEAN NOT NULL DEFAULT TRUE,
    requires_document BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS holiday (
    holiday_date DATE NOT NULL,
    name VARCHAR(120) NOT NULL,
    PRIMARY KEY (holiday_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS leave_request (
    id INT NOT NULL AUTO_INCREMENT,
    employee_id INT NOT NULL,
    manager_id INT NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    working_days INT NOT NULL DEFAULT 1,
    leave_type VARCHAR(50) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    attachment_path VARCHAR(500) NOT NULL DEFAULT '',
    status VARCHAR(32) NOT NULL,
    manager_decision_by VARCHAR(23) NULL,
    hr_decision_by VARCHAR(23) NULL,
    decision_note VARCHAR(300) NOT NULL DEFAULT '',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_v1_leave_emp FOREIGN KEY (employee_id) REFERENCES employee (id),
    CONSTRAINT fk_v1_leave_mgr FOREIGN KEY (manager_id) REFERENCES employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS leave_balance_tx (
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
    CONSTRAINT fk_v1_lbt_emp FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS work_shift (
    id INT NOT NULL AUTO_INCREMENT,
    name VARCHAR(60) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    grace_minutes INT NOT NULL DEFAULT 15,
    break_minutes INT NOT NULL DEFAULT 60,
    standard_minutes INT NOT NULL DEFAULT 480,
    overnight BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (id),
    UNIQUE KEY uk_v1_shift_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS attendance (
    id INT NOT NULL AUTO_INCREMENT,
    employee_id INT NOT NULL,
    work_date DATE NOT NULL,
    check_in DATETIME NOT NULL,
    check_out DATETIME NULL,
    worked_minutes INT NOT NULL DEFAULT 0,
    overtime_minutes INT NOT NULL DEFAULT 0,
    late_minutes INT NOT NULL DEFAULT 0,
    status VARCHAR(24) NOT NULL DEFAULT 'PRESENT',
    notes VARCHAR(255) NOT NULL DEFAULT '',
    PRIMARY KEY (id),
    UNIQUE KEY uk_v1_att_emp_day (employee_id, work_date),
    CONSTRAINT fk_v1_att_emp FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS salary_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id INT NOT NULL,
    previous_salary DECIMAL(12, 2) NOT NULL,
    new_salary DECIMAL(12, 2) NOT NULL,
    effective_date DATE NOT NULL,
    reason VARCHAR(255) NOT NULL,
    approved_by VARCHAR(23) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_v1_sh_emp FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS payroll_run (
    id INT NOT NULL AUTO_INCREMENT,
    pay_year INT NOT NULL,
    pay_month INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    generated_by VARCHAR(23) NOT NULL,
    generated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finalized_by VARCHAR(23) NULL,
    finalized_at TIMESTAMP NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_v1_payroll_period (pay_year, pay_month)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS payroll_entry (
    id BIGINT NOT NULL AUTO_INCREMENT,
    run_id INT NOT NULL,
    employee_id INT NOT NULL,
    base_salary DECIMAL(12, 2) NOT NULL,
    allowances DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    bonuses DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    overtime_hours DECIMAL(8, 2) NOT NULL DEFAULT 0.00,
    overtime_pay DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    unpaid_leave_days INT NOT NULL DEFAULT 0,
    unpaid_leave_deduction DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    gross_pay DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    tax_deduction DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    employee_pension DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    employer_pension DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    other_deductions DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    net_pay DECIMAL(12, 2) NOT NULL,
    notes VARCHAR(255) NOT NULL DEFAULT '',
    PRIMARY KEY (id),
    UNIQUE KEY uk_v1_payroll_run_emp (run_id, employee_id),
    CONSTRAINT fk_v1_pe_run FOREIGN KEY (run_id) REFERENCES payroll_run (id),
    CONSTRAINT fk_v1_pe_emp FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS performance_review (
    id BIGINT NOT NULL AUTO_INCREMENT,
    employee_id INT NOT NULL,
    reviewer_employee_id INT NULL,
    review_period VARCHAR(32) NOT NULL,
    rating INT NOT NULL,
    quality_score INT NOT NULL DEFAULT 3,
    productivity_score INT NOT NULL DEFAULT 3,
    teamwork_score INT NOT NULL DEFAULT 3,
    communication_score INT NOT NULL DEFAULT 3,
    punctuality_score INT NOT NULL DEFAULT 3,
    goals_summary VARCHAR(500) NOT NULL DEFAULT '',
    strengths VARCHAR(500) NOT NULL DEFAULT '',
    improvements VARCHAR(500) NOT NULL DEFAULT '',
    status VARCHAR(24) NOT NULL DEFAULT 'SUBMITTED',
    reviewed_by VARCHAR(23) NOT NULL,
    reviewed_at DATE NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_v1_pr_emp FOREIGN KEY (employee_id) REFERENCES employee (id),
    CONSTRAINT fk_v1_pr_rev FOREIGN KEY (reviewer_employee_id) REFERENCES employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS employee_document (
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
    CONSTRAINT fk_v1_doc_emp FOREIGN KEY (employee_id) REFERENCES employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS notification (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_username VARCHAR(23) NOT NULL,
    category VARCHAR(24) NOT NULL DEFAULT 'INFO',
    title VARCHAR(140) NOT NULL,
    message VARCHAR(400) NOT NULL,
    target_view VARCHAR(40) NOT NULL DEFAULT '',
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS announcement (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(140) NOT NULL,
    body VARCHAR(1000) NOT NULL,
    audience_role VARCHAR(16) NOT NULL DEFAULT 'ALL',
    publish_date DATE NOT NULL,
    expiry_date DATE NULL,
    created_by VARCHAR(23) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS system_setting (
    setting_key VARCHAR(64) NOT NULL,
    setting_value VARCHAR(255) NOT NULL,
    description VARCHAR(255) NOT NULL DEFAULT '',
    updated_by VARCHAR(23) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (setting_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS tax_bracket (
    id INT NOT NULL AUTO_INCREMENT,
    min_income DECIMAL(12, 2) NOT NULL,
    max_income DECIMAL(12, 2) NULL,
    rate_percent DECIMAL(5, 2) NOT NULL,
    deduction_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS audit_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    actor VARCHAR(23) NOT NULL,
    action VARCHAR(80) NOT NULL,
    module VARCHAR(40) NOT NULL DEFAULT 'GENERAL',
    target VARCHAR(120) NOT NULL,
    outcome VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    details VARCHAR(500) NOT NULL DEFAULT '',
    occurred_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Seed default admin (password 'chemeda' is transparently upgraded to BCrypt on first login)
INSERT IGNORE INTO hr_user (username, password_hash, role, active, must_change_password)
VALUES ('lami', 'chemeda', 'ADMIN', TRUE, FALSE);

INSERT IGNORE INTO department (code, name, description, location, budget) VALUES
    ('ENG', 'Engineering', 'Software & Infrastructure Engineering', 'Main Office', 250000.00),
    ('HR', 'Human Resources', 'People Operations & Talent', 'Main Office', 120000.00),
    ('FIN', 'Finance', 'Accounting & Payroll Operations', 'Main Office', 150000.00),
    ('OPS', 'Operations', 'Business & Facilities Operations', 'Main Office', 180000.00);

INSERT IGNORE INTO leave_type_policy (code, display_name, annual_quota, carry_forward_max, paid, requires_document, active) VALUES
    ('ANNUAL', 'Annual Leave', 20, 5, TRUE, FALSE, TRUE),
    ('SICK', 'Sick Leave', 10, 0, TRUE, FALSE, TRUE),
    ('UNPAID', 'Unpaid Leave', 30, 0, FALSE, FALSE, TRUE),
    ('MATERNITY', 'Maternity Leave', 90, 0, TRUE, TRUE, TRUE),
    ('PATERNITY', 'Paternity Leave', 10, 0, TRUE, FALSE, TRUE),
    ('EMERGENCY', 'Emergency Leave', 5, 0, TRUE, FALSE, TRUE),
    ('MARRIAGE', 'Marriage Leave', 5, 0, TRUE, FALSE, TRUE),
    ('BEREAVEMENT', 'Bereavement Leave', 5, 0, TRUE, FALSE, TRUE);

INSERT IGNORE INTO work_shift (id, name, start_time, end_time, grace_minutes, break_minutes, standard_minutes, overnight)
VALUES (1, 'Standard Day', '09:00:00', '17:00:00', 15, 60, 480, FALSE);

INSERT IGNORE INTO system_setting (setting_key, setting_value, description) VALUES
    ('organization_name', 'Employee Information System', 'Organization display name'),
    ('currency_symbol', 'ETB', 'Payroll and budget currency'),
    ('timezone', 'Africa/Addis_Ababa', 'Configured organization timezone'),
    ('working_days_per_month', '22', 'Working days per month divisor'),
    ('monthly_hours', '160', 'Monthly working hours for overtime hourly rate'),
    ('overtime_multiplier', '1.50', 'Overtime multiplier'),
    ('employee_pension_rate', '7.00', 'Employee pension percentage'),
    ('employer_pension_rate', '11.00', 'Employer pension percentage');

INSERT INTO tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 0.00, 600.00, 0.00, 0.00, TRUE FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM tax_bracket);
INSERT INTO tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 600.01, 1650.00, 10.00, 60.00, TRUE FROM DUAL WHERE (SELECT COUNT(*) FROM tax_bracket) = 1;
INSERT INTO tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 1650.01, 3200.00, 15.00, 142.50, TRUE FROM DUAL WHERE (SELECT COUNT(*) FROM tax_bracket) = 2;
INSERT INTO tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 3200.01, 5250.00, 20.00, 302.50, TRUE FROM DUAL WHERE (SELECT COUNT(*) FROM tax_bracket) = 3;
INSERT INTO tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 5250.01, 7800.00, 25.00, 565.00, TRUE FROM DUAL WHERE (SELECT COUNT(*) FROM tax_bracket) = 4;
INSERT INTO tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 7800.01, 10900.00, 30.00, 955.00, TRUE FROM DUAL WHERE (SELECT COUNT(*) FROM tax_bracket) = 5;
INSERT INTO tax_bracket (min_income, max_income, rate_percent, deduction_amount, active)
SELECT 10900.01, NULL, 35.00, 1500.00, TRUE FROM DUAL WHERE (SELECT COUNT(*) FROM tax_bracket) = 6;
