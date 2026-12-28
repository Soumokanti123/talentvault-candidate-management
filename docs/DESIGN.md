# Technical & Design Document — TalentVault

## 1. Goals & Scope

TalentVault is a focused Candidate Management System designed for recruiters and hiring managers to create, view, update, soft-delete, search, filter, and annotate candidate profiles.

Design priorities:
- **Zero-setup evaluation**: Runs immediately with `./mvnw spring-boot:run` using a file-backed H2 database, while remaining 100% portable to PostgreSQL 16 via Flyway.
- **Strong engineering fundamentals**: Clean layering, normalized schema, explicit validation, predictable error contract, optimistic locking, observability, and layered automated tests.
- **Right-sized architecture**: Avoids premature distributed complexity (microservices, Kafka, Elasticsearch) for the current scope, while documenting a clear evolution path for hyper-scale.

---

## 2. High-Level Architecture

```mermaid
flowchart LR
    UI["Web UI / API Clients"] --> F["Servlet Filters\n(CorrelationIdFilter + SecurityHeadersFilter)"]
    F --> C["CandidateController\n(/api/v1/candidates)"]
    C --> S["CandidateService\n(Business Rules, State Machine, Validation)"]
    S --> R["Spring Data JPA Repositories\n+ CandidateSpecifications"]
    R --> DB[("H2 File DB / PostgreSQL 16\n(Flyway Migrations)")]
    C --> E["GlobalExceptionHandler\n(RFC 7807 ProblemDetail)"]
```

### Layer Responsibilities
- **`config/`**: Cross-cutting concerns (`CorrelationIdFilter` populates SLF4J MDC and echoes `X-Request-Id`; `SecurityHeadersFilter` applies baseline HTTP hardening headers; `AppConfig` configures CORS and UTC `Clock`; `OpenApiConfig` exposes Swagger metadata).
- **`controller/`**: Thin HTTP boundary performing Bean Validation (`@Valid`), query-parameter binding, `201 Created` `Location` headers, and CSV serialization with formula-injection neutralization.
- **`service/`**: Transactional domain workflows, email/currency/skill normalization, range/sort validation, hiring status state machine enforcement, and optimistic-locking checks.
- **`repository/`**: Spring Data JPA interfaces plus `CandidateSpecifications` using Criteria API `EXISTS` subqueries for composable multi-criteria filtering without duplicating rows or breaking pagination counts.
- **`domain/`**: JPA entities (`Candidate`, `Skill`, `CandidateNote`), enums (`CandidateStatus`, `CandidateSource`, `SkillMatchMode`).
- **`dto/`**: Immutable Java `record` payloads preventing entity exposure and mass-assignment bugs.
- **`exception/`**: Domain exceptions mapped centrally to RFC 7807 `ProblemDetail` payloads.

---

## 3. Data Model

```mermaid
erDiagram
    CANDIDATES {
        uuid id PK
        varchar first_name
        varchar last_name
        varchar email
        varchar phone
        varchar current_title
        varchar current_company
        varchar location
        numeric years_of_experience
        numeric expected_salary
        varchar currency
        varchar status
        varchar source
        varchar linkedin_url
        varchar resume_url
        text summary
        bigint version
        timestamptz created_at
        timestamptz updated_at
        timestamptz deleted_at
        bigint deleted_epoch
    }
    SKILLS {
        uuid id PK
        varchar name UK
    }
    CANDIDATE_SKILLS {
        uuid candidate_id PK, FK
        uuid skill_id PK, FK
    }
    CANDIDATE_NOTES {
        uuid id PK
        uuid candidate_id FK
        varchar author
        text content
        timestamptz created_at
    }

    CANDIDATES ||--o{ CANDIDATE_SKILLS : has
    SKILLS ||--o{ CANDIDATE_SKILLS : tagged_on
    CANDIDATES ||--o{ CANDIDATE_NOTES : annotated_with
```

### Notable Data-Modelling Decisions
1. **UUID Primary Keys**: Avoids exposing sequential business IDs (IDOR/enumeration risk) and enables future horizontal sharding / offline ID generation.
2. **Soft Delete with Portable Email Uniqueness (`deleted_epoch`)**:
   - Recruiters often need audit history when a candidate is removed, so `DELETE` sets `deleted_at` and Hibernate's `@SQLRestriction("deleted_at IS NULL")` excludes deleted rows from normal queries.
   - A naive `UNIQUE (email)` constraint blocks re-creating a candidate with the same email after soft deletion. Partial unique indexes (`WHERE deleted_at IS NULL`) solve this in PostgreSQL but are not portable to H2. Storing `deleted_epoch = 0` for active records and `now.toEpochMilli()` on deletion with `UNIQUE (email, deleted_epoch)` works identically across H2, PostgreSQL, and MySQL.
3. **Normalized `skills` + `candidate_skills` Join Table**:
   - Prevents duplicate spelling variants (`Java`, `java`, `JAVA`) via canonical normalization and supports fast indexed lookups for skill filtering and autocomplete.
4. **Optimistic Locking (`@Version`)**:
   - Prevents lost updates when two recruiters edit the same candidate simultaneously; stale writes return `409 Conflict` (`CONCURRENT_MODIFICATION`).
5. **Key Indexes**:
   - Composite indexes on `(status, deleted_at)` and `(location, deleted_at)`, plus indexes on `years_of_experience`, `expected_salary`, `source`, `created_at`, `candidate_skills(skill_id, candidate_id)`, and `candidate_notes(candidate_id, created_at)`.
6. **Database Config Safety**:
   - `spring.jpa.open-in-view=false` prevents accidental lazy-loading queries during JSON serialization.
   - `spring.jpa.hibernate.ddl-auto=validate` guarantees Flyway is the single source of truth for schema changes.
   - `default_batch_fetch_size=50` eliminates N+1 fetches when mapping paginated candidate pages to their skill sets.

---

## 4. API Design, Status Workflow & Error Handling

### Pipeline State Transitions
`CandidateStatus` enforces realistic hiring transitions:
- `NEW` → `SCREENING`, `INTERVIEW`, `REJECTED`, `WITHDRAWN`
- `SCREENING` → `INTERVIEW`, `OFFER`, `REJECTED`, `WITHDRAWN`
- `INTERVIEW` → `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`
- `OFFER` → `HIRED`, `REJECTED`, `WITHDRAWN`
- `REJECTED` / `WITHDRAWN` → `SCREENING` (explicit reopen)
- `HIRED` → terminal (no transitions allowed)

Same-status updates are idempotent (`200 OK`). Invalid transitions return `422 Unprocessable Entity` (`INVALID_STATUS_TRANSITION`).

### Search & Multi-Criteria Filtering
`CandidateSpecifications` combines predicates with `AND`, and uses **correlated `EXISTS` subqueries** for skill filtering (`ALL` emits one `EXISTS` per required skill; `ANY` emits one `EXISTS` with `IN (...)`). This keeps Hibernate's `COUNT(*)` query exact without needing `DISTINCT` over outer joins.

### RFC 7807 Error Contract
All errors share a consistent `ProblemDetail` structure:
```json
{
  "type": "https://talentvault.local/errors/validation-failed",
  "title": "Validation Failed",
  "status": 400,
  "detail": "One or more fields are invalid.",
  "errorCode": "VALIDATION_FAILED",
  "timestamp": "2026-12-20T10:00:00Z",
  "requestId": "9a1c3f...",
  "errors": {
    "email": "Email must be a valid email address"
  }
}
```
Stack traces and internal SQL errors are never exposed to clients.

---

## 5. Security & Observability

- **SQL Injection Prevention**: 100% parameterized JPA Criteria queries; free-text search escapes `\`, `%`, and `_`.
- **Property / DoS Protection**: Allowlisted `sortBy` fields (`ALLOWED_SORT_FIELDS`), capped page size (`max 100`), capped export (`1,000` rows), strict JSON (`fail-on-unknown-properties: true`).
- **XSS & Formula Injection Protection**: URLs restricted to `http://`/`https://` (blocks `javascript:`); UI builds DOM nodes via `textContent` instead of unsafe `innerHTML`; CSV export prefixes `=`, `+`, `-`, `@`, `\t`, `\r` cells with `'`.
- **Defensive Headers**: `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY` (outside local H2 console), `Referrer-Policy: strict-origin-when-cross-origin`, and `Cache-Control: no-store` on `/api/**`.
- **Observability**: `X-Request-Id` correlation header propagated into SLF4J MDC logs; Spring Boot Actuator exposes `/actuator/health`, `/actuator/info`, and `/actuator/metrics`.

---

## 6. Key Trade-Offs

| Decision | Benefit | Trade-Off / Future Step |
| --- | --- | --- |
| Modular monolith (single Spring Boot app) | Simple to build, test, debug, and reason about | Split into services only when team/scaling boundaries justify it |
| Embedded H2 file DB by default (+ PostgreSQL profile) | Zero external dependency to run locally | Full-text performance differs from PostgreSQL; prod uses PostgreSQL 16 + OpenSearch |
| Lightweight HTML/CSS/JS UI instead of React/Vite | Zero Node build overhead; instant startup with `./mvnw spring-boot:run` | For complex ATS workflows, migrate UI to React/Vue + TypeScript + state caching |
| No authentication wall in local demo | Evaluators can immediately test UI & Swagger | Production requires OAuth2/OIDC (JWT) + RBAC + tenant scoping (see Section 7) |
| Manual DTO mapping & explicit Java (no Lombok) | Zero JDK 25 annotation-processing friction; very readable | Slightly more boilerplate than MapStruct/Lombok |

---

## 7. Scaling & Evolution Strategy (10M+ Candidates, 100K+ Recruiters)

If usage grows from a single team's pipeline to a global multi-tenant SaaS platform (similar to Recruit CRM with millions of candidates and tens of thousands of concurrent recruiters), I would evolve the system incrementally without rewriting it from scratch:

```mermaid
flowchart TB
    Users["Recruiters / Web SPA (CloudFront + S3)"] --> WAF["AWS WAF + ALB + API Gateway"]
    WAF --> Auth["AuthN/AuthZ\n(OAuth2/OIDC JWT + RBAC + Tenant Context)"]
    Auth --> API["Stateless Spring Boot Pods (EKS / ECS Fargate)\nAutoscaled on CPU/Latency"]
    API --> Redis[("Redis Cluster\n(Stats, Autocomplete, Rate Limiting)")]
    API --> PG_W[("PostgreSQL Primary\n(RDS / Aurora, Partitioned by tenant_id)")]
    API --> PG_R[("PostgreSQL Read Replicas\n(Detail Reads, Exports)")]
    PG_W --> CDC["Outbox Table + Debezium / Kafka (MSK)"]
    CDC --> Search[("OpenSearch Cluster\n(Full-Text, Fuzzy, Faceted Filters)")]
    CDC --> Async["Async Workers\n(Resume Parsing, Bulk CSV Export, Webhooks)"]
    API --> Search
    Async --> S3[("S3 Encrypted Buckets\n(Resumes & Export Files)")]
```

### Phased Evolution Plan

1. **Multi-Tenancy, Security & Governance (Day 1 of SaaS)**
   - Add `tenant_id` to all core tables and enforce tenant isolation via Spring Security + PostgreSQL Row-Level Security (RLS) so cross-tenant data leaks are impossible even if a query forgets a filter.
   - Add OAuth2/OIDC JWT authentication, role-based access control (`ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `READ_ONLY`), field-level PII masking, encryption at rest (KMS) and in transit (TLS 1.3), and Redis-backed API rate limiting.
   - Maintain an append-only `audit_logs` table (who viewed/exported/updated PII) and automated retention/GDPR right-to-be-forgotten purge jobs.

2. **Database Scalability**
   - Move exclusively to managed PostgreSQL (AWS RDS / Aurora) with PgBouncer connection pooling.
   - Replace leading-wildcard `LIKE '%term%'` queries with `pg_trgm` GIN indexes / `tsvector` as an interim step, then offload search to OpenSearch.
   - Switch from offset pagination (`LIMIT/OFFSET`, which degrades at high page numbers) to **cursor/keyset pagination** (`WHERE (created_at, id) < (:cursorTs, :cursorId) ORDER BY created_at DESC, id DESC`).
   - Partition large tables (`candidates`, `candidate_notes`, `audit_logs`) by hash of `tenant_id` (or range on `created_at` for logs/notes) and route non-critical reads to read replicas.

3. **Search Engine Offload (Critical for Candidate Search)**
   - Relational `LIKE` across 8 columns does not scale efficiently past a few hundred thousand rows.
   - Adopt the **Transactional Outbox + CDC (Debezium → Kafka/MSK)** pattern to stream candidate changes into **OpenSearch / Elasticsearch** asynchronously.
   - OpenSearch enables sub-100ms relevance ranking, typo tolerance, synonym expansion (`JS` ↔ `JavaScript`, `Postgres` ↔ `PostgreSQL`), faceted counts (e.g. live counts by location/skill/status), and resume full-text indexing.

4. **Caching & Asynchronous Processing**
   - Cache hot read-heavy endpoints (`/stats`, `/skills`, tenant metadata) in **Redis** with short TTLs and event-driven invalidation.
   - Move large CSV exports, bulk imports, email notifications, and resume parsing (uploading files via S3 pre-signed URLs) to async background jobs (`SQS`/`Kafka`) with job status polling/webhooks so API threads stay fast and non-blocking.

5. **Observability, Reliability & Operations**
   - Distributed tracing with OpenTelemetry (propagating trace/request IDs across API → DB → Kafka → OpenSearch), Prometheus/Grafana dashboards, SLO alerts (p95/p99 latency, error rate, DB pool saturation, CDC lag), blue/green deployments, and automated chaos/load testing (k6/Gatling) in CI.
   - Extract bounded contexts into separate services **only** when scaling or deployment cadence diverges (e.g., Search/Indexing Service, Document/Resume Parsing Service, Notification Service, Core Candidate Service).
