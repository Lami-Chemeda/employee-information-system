# Employee Information System (EIS v2.0)

A layered Java 17 Swing Employee Information & HR Management System backed by MySQL.

## Project Structure

```text
src/main/java/com/eims/
├── app/        # Main entry point (Main)
├── config/     # Environment DB config, bounded JDBC connection pool, schema inspector
├── model/      # Domain enums, input/output records, and session model
├── security/   # PBKDF2-HMAC-SHA256 password hashing and password-change validation
├── dao/        # Parameterized JDBC DAOs, transactions, and audit logging
├── service/    # Validation, business services, and CSV/HTML report exports
└── ui/         # Modern Nimbus workspace, KPI dashboard, dialogs, and payslip viewer
```

## Requirements

- JDK 17 or newer and Maven 3.8 or newer
- MySQL 8 or compatible MariaDB

## Database Setup

### Quick One-Command Setup (Recommended)
Run the automated setup script (works for both fresh databases and upgrades from older versions, and configures the `eis_app` user):

```bash
bash database/setup-mysql.sh 'YOUR_DB_PASSWORD'
```

### Manual Setup
For a **new installation**, run all three scripts in order:

```bash
sudo mysql < database/schema.sql
sudo mysql < database/hr-upgrade.sql
sudo mysql < database/v2-professional-upgrade.sql
sudo mysql < database/v3-blueprint-upgrade.sql
```

For an **existing installation**, back up both databases first:

```bash
sudo mysqldump --databases employees employeeinfo > "$HOME/eims-backup.sql"
```

If upgrading from the original pre-HR schema, run `database/upgrade-existing.sql`, then `database/hr-upgrade.sql`, and then `database/v2-professional-upgrade.sql`.

Apply database grants for the application user:

```sql
CREATE USER IF NOT EXISTS 'eis_app'@'localhost' IDENTIFIED BY 'YOUR_DB_PASSWORD';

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
```

## Build and Run

```bash
export EIS_DB_USER=eis_app
export EIS_DB_PASSWORD='YOUR_DB_PASSWORD'
mvn clean package
java -jar target/employee-information-system.jar
```

Optional environment variables: `EIS_DB_HOST` (default `localhost`), `EIS_DB_PORT` (default `3306`), and `EIS_DB_SCHEMA` (default `employeeinfo`).

Demo admin credentials for a fresh database: `lami` / `chemeda` (change via **Account > Change password**).

## Key Features

- **Dashboard & Action Inbox**: Live KPI cards, department headcount chart, and role-aware alerts (pending leave reviews, expiring documents, open check-in reminders, unlinked accounts).
- **Employee Directory & Lifecycle**: Employee codes (`EMP-0001`), date of birth, contract types, emergency contacts, HR profile management with department/manager dropdowns, salary revision history, and soft-delete offboarding.
- **Departments**: Dedicated department directory with codes, locations, annual budgets, department heads, headcount, and salary totals.
- **Leave & Holidays**: Configurable leave types & annual quotas, balance tracking, overlap detection, public holiday exclusion, and two-stage Manager -> HR/Admin approval with decision notes.
- **Attendance & Shifts**: Daily check-in/out with shift rules (worked hours, late minutes, overtime), HR corrections, and monthly attendance summaries.
- **Payroll & Payslips**: Monthly draft/finalized payroll runs integrating overtime pay, unpaid leave deductions, and progressive income tax, plus printable HTML payslips.
- **Performance & Documents**: Rating-based performance reviews with employee acknowledgement, plus document tracking with expiry status alerts.
- **Security, Self-Registration & Auditing**: PBKDF2-SHA256 hashing, employee self-registration (`Create account`) requiring admin verification/approval (`Account Requests`) before sign-in, forced first-login password rotation for admin-reset passwords, action audit trail, and formula-safe CSV/HTML export.

## Tests

- `mvn test` runs all unit tests cleanly offline.
- MySQL integration tests (`HrServiceMySqlTest`, `AccountPasswordsMySqlTest`) run when explicitly enabled via `EIS_HR_TEST_CONFIRM_DISPOSABLE=YES` (or `EIS_TEST_MYSQL_URL`) against a disposable database.
