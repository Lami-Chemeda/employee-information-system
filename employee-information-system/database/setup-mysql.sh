#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APP_PASSWORD="${1:-EisPass123!}"

echo "Applying database schema and upgrades..."
sudo mysql < "$SCRIPT_DIR/schema.sql"
sudo mysql < "$SCRIPT_DIR/upgrade-existing.sql"
sudo mysql < "$SCRIPT_DIR/hr-upgrade.sql"
sudo mysql < "$SCRIPT_DIR/v2-professional-upgrade.sql"
sudo mysql < "$SCRIPT_DIR/v3-blueprint-upgrade.sql"

echo "Ensuring seeded admin 'lami' has no duplicate login rows..."
sudo mysql <<'SQL'
DELETE FROM employees.login
WHERE username = 'lami'
  AND NOT (
    password LIKE 'pbkdf2-sha256$%'
    OR password = 'chemeda'
  );

CREATE TEMPORARY TABLE employees.tmp_lami_keep AS
SELECT username, password, role
FROM employees.login
WHERE username = 'lami'
ORDER BY (password LIKE 'pbkdf2-sha256$%') DESC
LIMIT 1;

DELETE FROM employees.login WHERE username = 'lami';
INSERT INTO employees.login (username, password, role)
SELECT username, password, 'ADMIN' FROM employees.tmp_lami_keep;
DROP TEMPORARY TABLE employees.tmp_lami_keep;

INSERT INTO employeeinfo.hr_user (username, role, active, must_change_password)
VALUES ('lami', 'ADMIN', TRUE, FALSE)
ON DUPLICATE KEY UPDATE role = 'ADMIN', active = TRUE;
SQL

echo "Configuring MySQL application user 'eis_app'@'localhost'..."
sudo mysql <<SQL
CREATE USER IF NOT EXISTS 'eis_app'@'localhost' IDENTIFIED BY '${APP_PASSWORD}';
ALTER USER 'eis_app'@'localhost' IDENTIFIED BY '${APP_PASSWORD}';

GRANT SELECT, INSERT, UPDATE ON employees.login TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON employeeinfo.employee TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON employeeinfo.hr_user TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON employeeinfo.hr_profile TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON employeeinfo.department TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON employeeinfo.leave_type_policy TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON employeeinfo.holiday TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON employeeinfo.leave_request TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON employeeinfo.work_shift TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON employeeinfo.attendance TO 'eis_app'@'localhost';
GRANT SELECT, INSERT ON employeeinfo.salary_history TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON employeeinfo.payroll_run TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON employeeinfo.payroll_entry TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON employeeinfo.performance_review TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON employeeinfo.employee_document TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON employeeinfo.account_request TO 'eis_app'@'localhost';
GRANT SELECT, INSERT ON employeeinfo.leave_balance_tx TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON employeeinfo.system_setting TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON employeeinfo.tax_bracket TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON employeeinfo.notification TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON employeeinfo.announcement TO 'eis_app'@'localhost';
GRANT SELECT, INSERT ON employeeinfo.audit_event TO 'eis_app'@'localhost';
GRANT SELECT ON employeeinfo.schema_version TO 'eis_app'@'localhost';
FLUSH PRIVILEGES;
SQL

echo "Done! Start the application with:"
echo "  export EIS_DB_USER=eis_app"
echo "  export EIS_DB_PASSWORD='${APP_PASSWORD}'"
echo "  java -jar target/employee-information-system.jar"
