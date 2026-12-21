-- Flyway V2: Upgrade existing Swing-era MySQL tables so Hibernate 6 validation and Spring Boot auth work out of the box.
-- Runs cleanly both on fresh databases (after V1) and on baselined legacy databases (where V1 was skipped by baseline-on-migrate).

-- 1. Ensure hr_user has password_hash column
SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'hr_user' AND column_name = 'password_hash');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE hr_user ADD COLUMN password_hash VARCHAR(255) NOT NULL DEFAULT '''' AFTER username',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2. Carry over existing passwords/hashes from legacy employees.login when present
SET @legacy_login_exists = (SELECT COUNT(*) FROM information_schema.tables
    WHERE table_schema = 'employees' AND table_name = 'login');
SET @sql = IF(@legacy_login_exists > 0,
    'UPDATE hr_user u JOIN employees.login l ON l.username COLLATE utf8mb4_unicode_ci = u.username COLLATE utf8mb4_unicode_ci SET u.password_hash = l.password WHERE u.password_hash = ''''',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Ensure seeded admin lami has a usable default password if still blank
UPDATE hr_user SET password_hash = 'chemeda' WHERE username = 'lami' AND password_hash = '';

-- 3. Align employee.sex to VARCHAR(3) for Hibernate 6 schema validation
ALTER TABLE employee MODIFY COLUMN sex VARCHAR(3) NOT NULL;
