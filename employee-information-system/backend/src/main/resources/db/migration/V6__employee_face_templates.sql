CREATE TABLE IF NOT EXISTS employee_face_template (
    employee_id INT NOT NULL,
    encrypted_descriptor LONGBLOB NOT NULL,
    consent_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    enrolled_by VARCHAR(23) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    failed_attempts INT NOT NULL DEFAULT 0,
    reset_locked_until TIMESTAMP NULL,
    PRIMARY KEY (employee_id),
    CONSTRAINT fk_employee_face_template_employee
        FOREIGN KEY (employee_id) REFERENCES employee(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
