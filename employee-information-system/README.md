# Employee Information System (EIS v2.0)

Modern full-stack web-based HR, Workforce, Leave, Attendance & Ethiopian Payroll Management platform migrated from Java Swing to **Java + Spring Boot (REST API + Spring Security + Spring Data JPA + Flyway + Swagger/OpenAPI)** and **React + TypeScript + Tailwind CSS + shadcn/ui + Recharts**.

---

## Architecture & Technology Stack

| Layer | Technology |
| --- | --- |
| **Frontend** | React 19, TypeScript, Vite, Tailwind CSS, shadcn/ui-style components, Recharts, Lucide Icons |
| **Backend** | Java (17/21), Spring Boot 3.4, Spring Web (REST API + JSON), Spring Security (JWT + RBAC), Spring Data JPA + Hibernate |
| **Database & Migration** | MySQL 8+ (`employeeinfo`), MySQL Connector/J, Flyway (`backend/src/main/resources/db/migration/V1__eis_full_schema.sql`) |
| **API Docs** | Swagger / OpenAPI 3 (`springdoc-openapi` at `/swagger-ui.html`) |
| **Testing** | Backend: JUnit 5 + Mockito (`mvn test`) • Frontend: Vitest + React Testing Library (`npm test`) |

---

## Implemented Modules

- **Authentication & Self-Service Password Recovery**: JWT sign-in (`STAFF`, `MANAGER`, `HR`, `ADMIN`), **Create Account** self-registration workflow held as `PENDING` until Administrator verification, **Forgot Password** instant 6-digit random numeric verification code (sent via SMTP when `EIS_MAIL_HOST` is configured, or shown on-screen in local dev mode), employee record linking, and forced/voluntary password rotation (`BCrypt` + legacy PBKDF2 auto-upgrade).
- **Role-Scoped Dashboard & Analytics**: Live KPI cards, department filter, Recharts workforce/leave breakdown chart, and Action Inbox alerts.
- **Employees, Org Chart, Onboarding & Departments**: Employee directory with photo uploads, HR job/department/manager/Bank/TIN assignment, interactive **Org Chart**, interactive **Onboarding Checklists**, salary revision history, offboarding workflow, and department budget tracking.
- **Attendance & Shifts**: Daily check-in/check-out, configurable work shift policy, automatic lateness/break/overtime calculation, missed-checkout flagging, and HR manual time correction.
- **Leave & Holidays**: Dynamic leave balance ledger, uploaded leave attachments, 2-stage Manager &rarr; HR approval pipeline, leave policy management, and public holiday calendar.
- **Payroll, Official PDF Payslips & Bank Export**: Configurable Ethiopian progressive income tax brackets, overtime multiplier, unpaid leave deduction, 7% / 11% pension calculation, draft adjustments, run finalization, downloadable **PDF Payslips**, and **Bank & Tax Export** CSV.
- **Reviews, Document Vault & Governance**: 5-criteria performance reviews with employee acknowledgment, real document file upload & secure download with expiry tracking, in-app notifications, announcements, system settings, paginated audit logs, and Docker deployment (`docker-compose.yml`).

---

## Project Structure

- `backend/` — Spring Boot REST API, JPA entities, Flyway SQL migrations, JWT security, JUnit 5 & Mockito tests
- `frontend/` — React + TypeScript + Tailwind CSS + Recharts SPA + Vitest tests
- `database/` — MySQL setup helper (`database/setup-mysql.sh`) and historical SQL scripts
- `docs/` — System UML diagrams (`docs/use-case-diagram.png`)

---

## Prerequisites

- **Java 17 or Java 21 JDK** & **Maven 3.9+**
- **Node.js 20+** & **npm**
- **MySQL 8.x**

---

## Quick Start

### 1. Provision MySQL Database & User

```bash
bash database/setup-mysql.sh 'EisPass123!'
```

### Quickest Way: Run Both Side-by-Side with One Command

```bash
bash start-dev.sh
```

Or run them manually in two separate terminals:

### 2. Run the Spring Boot Backend (Terminal 1 — port `8080`)

```bash
export EIS_DB_USER=eis_app
export EIS_DB_PASSWORD='EisPass123!'
cd backend
mvn spring-boot:run
```

Flyway automatically applies/validates `employeeinfo` schema migrations on startup.
Interactive Swagger UI is available at: `http://localhost:8080/swagger-ui.html`

### 3. Run the React Frontend (port `5173`)

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173` in your browser (Vite proxies `/api` requests to `http://localhost:8080`).

### Seeded Administrator Credentials

- **Username:** `lami`
- **Password:** `chemeda`

---

## Automated Tests & Production Build

```bash
# Backend unit & Mockito service tests
cd backend && mvn test

# Frontend unit & component tests + TypeScript/Vite build
cd frontend && npm test && npm run build
```
