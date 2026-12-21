-- Run after schema.sql on a new installation, or upgrade-existing.sql on an
-- existing installation. This adds HR tables without deleting existing rows.
CREATE TABLE IF NOT EXISTS employeeinfo.hr_user (
    username VARCHAR(23) NOT NULL,
    role VARCHAR(16) NOT NULL,
    employee_id INT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (username),
    UNIQUE KEY uk_hr_user_employee (employee_id),
    CONSTRAINT fk_hr_user_employee FOREIGN KEY (employee_id)
        REFERENCES employeeinfo.employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE IF NOT EXISTS employeeinfo.hr_profile (
    employee_id INT NOT NULL,
    job_title VARCHAR(100) NOT NULL DEFAULT '',
    department VARCHAR(100) NOT NULL DEFAULT '',
    hire_date DATE NULL,
    employment_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    email VARCHAR(254) NOT NULL DEFAULT '',
    manager_id INT NULL,
    PRIMARY KEY (employee_id),
    CONSTRAINT fk_hr_profile_employee FOREIGN KEY (employee_id)
        REFERENCES employeeinfo.employee (id),
    CONSTRAINT fk_hr_profile_manager FOREIGN KEY (manager_id)
        REFERENCES employeeinfo.employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS employeeinfo.leave_request (
    id INT NOT NULL AUTO_INCREMENT,
    employee_id INT NOT NULL,
    manager_id INT NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    leave_type VARCHAR(50) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(32) NOT NULL,
    manager_decision_by VARCHAR(23) NULL,
    hr_decision_by VARCHAR(23) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_leave_employee (employee_id),
    KEY idx_leave_manager_status (manager_id, status),
    CONSTRAINT fk_leave_employee FOREIGN KEY (employee_id)
        REFERENCES employeeinfo.employee (id),
    CONSTRAINT fk_leave_manager FOREIGN KEY (manager_id)
        REFERENCES employeeinfo.employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS employeeinfo.attendance (
    id INT NOT NULL AUTO_INCREMENT,
    employee_id INT NOT NULL,
    work_date DATE NOT NULL,
    check_in DATETIME NOT NULL,
    check_out DATETIME NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_attendance_employee_day (employee_id, work_date),
    CONSTRAINT fk_attendance_employee FOREIGN KEY (employee_id)
        REFERENCES employeeinfo.employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS employeeinfo.audit_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    actor VARCHAR(23) NOT NULL,
    action VARCHAR(80) NOT NULL,
    target VARCHAR(120) NOT NULL,
    occurred_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_audit_occurred (occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT IGNORE INTO employeeinfo.hr_user (username, role)
SELECT DISTINCT username, 'ADMIN' FROM employees.login WHERE role = 'ADMIN';
