CREATE DATABASE IF NOT EXISTS employees
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS employees.login (
    id INT NOT NULL AUTO_INCREMENT,
    username VARCHAR(23) NOT NULL,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(16) NOT NULL DEFAULT 'STAFF',
    PRIMARY KEY (id),
    UNIQUE KEY uk_login_username (username)
);

INSERT IGNORE INTO employees.login (username, password, role) VALUES
    ('lami', 'chemeda', 'ADMIN'),
    ('temesgen', 'gebrie', 'STAFF');

CREATE DATABASE IF NOT EXISTS employeeinfo
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS employeeinfo.employee (
    id INT NOT NULL AUTO_INCREMENT,
    firstname VARCHAR(34) NOT NULL,
    lastname VARCHAR(34) NOT NULL,
    city VARCHAR(80) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    salary DECIMAL(12, 2) NOT NULL,
    age INT NOT NULL,
    sex CHAR(3) NOT NULL,
    PRIMARY KEY (id)
);
