SET @role_column_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = 'employees'
      AND table_name = 'login'
      AND column_name = 'role'
);
SET @migration_sql = IF(
    @role_column_exists = 0,
    'ALTER TABLE employees.login ADD COLUMN role VARCHAR(16) NOT NULL DEFAULT ''STAFF''',
    'SELECT 1'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

SET @password_length = (
    SELECT COALESCE(MAX(character_maximum_length), 0)
    FROM information_schema.columns
    WHERE table_schema = 'employees'
      AND table_name = 'login'
      AND column_name = 'password'
);
SET @migration_sql = IF(
    @password_length < 255,
    'ALTER TABLE employees.login MODIFY password VARCHAR(255) NOT NULL',
    'SELECT 1'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

ALTER TABLE employeeinfo.employee MODIFY phone VARCHAR(20) NOT NULL;
ALTER TABLE employeeinfo.employee MODIFY salary DECIMAL(12, 2) NOT NULL;

UPDATE employees.login
SET role = 'ADMIN'
WHERE username = 'lami';
