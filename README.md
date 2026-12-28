# TalentVault — Candidate Management System

A production-minded **Java / Spring Boot** web application for managing, searching, filtering, and collaborating on candidate records in a recruitment pipeline.

Built for the **Recruit CRM Software Engineer Assignment**, TalentVault ships with a versioned REST API (`/api/v1/candidates`), Flyway-managed relational persistence, OpenAPI / Swagger UI, a lightweight zero-build web UI, comprehensive automated tests, Docker Compose for PostgreSQL, and documentation covering architecture, scaling, and AI-assisted development.

---

## Key Capabilities

- **Full CRUD Lifecycle**: Create, view, update, and soft-delete candidates (`deleted_at` + audit-safe `deleted_epoch` allowing email reuse after deletion).
- **Free-Text Search**: Case-insensitive search across name, email, role, company, location, summary, and skills (with SQL wildcard escaping for `%`, `_`, and `\`).
- **Multi-Criteria Filtering**: Combine `status`, `source`, `location`, `skills` (`ALL` or `ANY` match), `minExperience`/`maxExperience`, `minExpectedSalary`/`maxExpectedSalary`, `createdAfter`/`createdBefore`, allowlisted sorting, and capped pagination.
- **Hiring Pipeline Workflow**: Explicit status transition rules (`CandidateStatus.canTransitionTo`) via `PATCH /api/v1/candidates/{id}/status`, plus optimistic locking (`@Version`) to prevent lost concurrent edits (`409 Conflict`).
- **Recruiter Notes & Stats**: Timestamped notes per candidate (`GET/POST /api/v1/candidates/{id}/notes`), live pipeline stats (`/stats`), skill autocomplete (`/skills`), and CSV export (`/export`) with formula-injection neutralization.
- **Validation & Error Contract**: Jakarta Bean Validation + RFC 7807 `ProblemDetail` responses with stable `errorCode`, `requestId`, and field-level `errors` — never leaking stack traces.
- **Zero-Setup Persistence**: File-backed H2 database (PostgreSQL compatibility mode) persisted under `./data/candidates` with Flyway migrations (`V1__init_schema.sql`, `V2__seed_sample_data.sql`). Switch to PostgreSQL 16 via `--spring.profiles.active=postgres` or `docker compose up`.

---

## Tech Stack

- **Language & Runtime**: Java 21 (bytecode target; verified on JDK 25)
- **Framework**: Spring Boot 3.5.16 (Web MVC, Data JPA, Validation, Actuator)
- **Database & Migrations**: H2 (default, file-backed, PostgreSQL mode) / PostgreSQL 16 + Flyway
- **API Docs**: SpringDoc OpenAPI 3 / Swagger UI (`2.8.17`)
- **Frontend**: Lightweight HTML/CSS/ES2022 JS served directly by Spring Boot (safe DOM rendering, zero build step)
- **Testing**: JUnit 5, Mockito, `@DataJpaTest`, `@WebMvcTest`, `@SpringBootTest` + MockMvc
- **DevOps**: Docker (multi-stage), Docker Compose, GitHub Actions CI

---

## Quick Start

### Prerequisites

- **JDK 21+** (verify with `java -version`)
- Internet access on first run to download Maven/dependencies (the Maven Wrapper is included — no global Maven install needed)
- *(Optional)* Docker Desktop for running with PostgreSQL

### 1. Run Locally (Embedded File-Backed H2)

**Windows (PowerShell):**
```powershell
.\mvnw.cmd spring-boot:run
```

**macOS / Linux:**
```bash
chmod +x mvnw
./mvnw spring-boot:run
```

> **Note:** On Windows, if `JAVA_HOME` points to `...\jdk-xx\bin`, remove `\bin` so `JAVA_HOME` points to the JDK root (e.g., `C:\Program Files\Java\jdk-25.0.2`).

Once started, open:

| Surface | URL |
| --- | --- |
| Web UI | http://localhost:8080 |
| Swagger UI (OpenAPI) | http://localhost:8080/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Health Check | http://localhost:8080/actuator/health |
| H2 Console (dev only) | http://localhost:8080/h2-console (`jdbc:h2:file:./data/candidates`, user `sa`, empty password) |

Data persists across restarts in `./data/candidates.mv.db`. To reset to the initial 10 seeded candidates, stop the app and delete the `./data/` directory.

### 2. Run with PostgreSQL (Docker Compose)

```bash
docker compose up --build
```

This starts PostgreSQL 16 and TalentVault with `SPRING_PROFILES_ACTIVE=postgres`, automatically running Flyway migrations and seeding sample records.

### 3. Run Automated Tests

```bash
# Linux / macOS
./mvnw test

# Windows PowerShell
.\mvnw.cmd test
```

---

## REST API Overview (`/api/v1/candidates`)

| Method | Endpoint | Description |
| --- | --- | --- |
| `POST` | `/api/v1/candidates` | Create a candidate (`201 Created`, `Location` header) |
| `GET` | `/api/v1/candidates` | Search, multi-filter, sort, and paginate candidates |
| `GET` | `/api/v1/candidates/{id}` | Retrieve a single candidate profile |
| `PUT` | `/api/v1/candidates/{id}` | Update candidate details (supports optimistic locking via `version`) |
| `PATCH` | `/api/v1/candidates/{id}/status` | Transition pipeline status (enforces state machine) |
| `DELETE` | `/api/v1/candidates/{id}` | Soft-delete a candidate (`204 No Content`) |
| `GET` | `/api/v1/candidates/{id}/notes` | List recruiter notes (newest first) |
| `POST` | `/api/v1/candidates/{id}/notes` | Add a recruiter note |
| `GET` | `/api/v1/candidates/stats` | Pipeline counts by status & average years of experience |
| `GET` | `/api/v1/candidates/skills` | Sorted list of all normalized skills |
| `GET` | `/api/v1/candidates/export` | Export filtered candidates to CSV (max 1,000 rows) |

### Example `curl` Requests

**Create a candidate:**
```bash
curl -i -X POST http://localhost:8080/api/v1/candidates \
  -H "Content-Type: application/json" \
  -d '{
    "firstName": "Meera",
    "lastName": "Iyer",
    "email": "meera.iyer@example.com",
    "currentTitle": "Senior Backend Engineer",
    "location": "Bengaluru, India",
    "yearsOfExperience": 5.5,
    "expectedSalary": 48000,
    "currency": "USD",
    "source": "REFERRAL",
    "skills": ["Java", "Spring Boot", "PostgreSQL", "AWS"]
  }'
```

**Search and combine multiple filters:**
```bash
curl "http://localhost:8080/api/v1/candidates?q=engineer&status=INTERVIEW&skills=java&skills=aws&skillMatch=ALL&minExperience=5&sortBy=yearsOfExperience&sortDir=desc&page=0&size=10"
```

**Trigger validation error (RFC 7807 `ProblemDetail`):**
```bash
curl -s -X POST http://localhost:8080/api/v1/candidates \
  -H "Content-Type: application/json" \
  -d '{"firstName":"","email":"bad-email","yearsOfExperience":90}' | jq
```

---

## Project Structure

```text
candidate-management/
├── .github/workflows/ci.yml        # GitHub Actions build & test pipeline
├── docs/
│   ├── DESIGN.md                   # Architecture, data model, trade-offs & scaling roadmap
│   └── AI_USAGE.md                 # AI-assisted development process & critical evaluation
├── src/main/java/com/recruitcrm/candidates/
│   ├── config/                     # Correlation ID MDC, security headers, CORS, OpenAPI
│   ├── controller/                 # REST API & CSV export
│   ├── domain/                     # Entities (Candidate, Skill, CandidateNote) & enums
│   ├── dto/                        # Immutable Java record request/response DTOs
│   ├── exception/                  # Domain exceptions & RFC 7807 GlobalExceptionHandler
│   ├── repository/                 # Spring Data JPA repositories & Specifications
│   └── service/                    # Business rules, state transitions, mapping
├── src/main/resources/
│   ├── db/migration/               # Flyway SQL migrations (schema + seed data)
│   ├── static/                     # Lightweight web UI (HTML/CSS/JS)
│   ├── application.yml             # Default config (file-backed H2)
│   └── application-postgres.yml    # PostgreSQL profile
├── src/test/java/                  # Unit, @DataJpaTest, @WebMvcTest & @SpringBootTest
├── Dockerfile
├── docker-compose.yml
└── pom.xml
```

---

## Documentation

- [Technical & Design Document (including Scaling Strategy)](docs/DESIGN.md)
- [AI Usage & Critical Evaluation Document](docs/AI_USAGE.md)
