#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APP_PASSWORD="${1:-EisPass123!}"

echo "Ensuring employeeinfo schema exists and applying legacy/base setup if needed..."
sudo mysql -e "CREATE DATABASE IF NOT EXISTS employeeinfo;"
sudo mysql < "$SCRIPT_DIR/schema.sql" || true
sudo mysql < "$SCRIPT_DIR/upgrade-existing.sql" || true
sudo mysql < "$SCRIPT_DIR/hr-upgrade.sql" || true
sudo mysql < "$SCRIPT_DIR/v2-professional-upgrade.sql" || true
sudo mysql < "$SCRIPT_DIR/v3-blueprint-upgrade.sql" || true

echo "Configuring MySQL application user 'eis_app'@'localhost' with Flyway & JPA privileges..."
sudo mysql <<SQL
CREATE USER IF NOT EXISTS 'eis_app'@'localhost' IDENTIFIED BY '${APP_PASSWORD}';
ALTER USER 'eis_app'@'localhost' IDENTIFIED BY '${APP_PASSWORD}';

GRANT ALL PRIVILEGES ON employeeinfo.* TO 'eis_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON employees.login TO 'eis_app'@'localhost';
FLUSH PRIVILEGES;
SQL

echo "Done! Start backend and frontend:"
echo "  export EIS_DB_USER=eis_app"
echo "  export EIS_DB_PASSWORD='${APP_PASSWORD}'"
echo "  cd backend && mvn spring-boot:run"
echo "  cd frontend && npm install && npm run dev"
