# AI Usage & Critical Evaluation — TalentVault

AI-assisted development was used intentionally throughout this project as an engineering accelerator, with all generated code reviewed, tested, and verified before committing.

---

## 1. Where AI Was Used

- **Project Scaffolding & Configuration**: Drafting `pom.xml`, `application.yml`, `application-postgres.yml`, Flyway SQL migrations, `Dockerfile`, `docker-compose.yml`, and `.github/workflows/ci.yml`.
- **Boilerplate & CRUD Implementation**: Generating Java `record` DTOs, JPA entity getters/setters, Spring Data repositories, OpenAPI annotations, and the lightweight HTML/CSS/JS frontend.
- **Test Case Drafting**: Generating initial unit, `@DataJpaTest`, `@WebMvcTest`, and end-to-end `@SpringBootTest` test scaffolds covering edge cases (wildcard escaping, optimistic locking, CSV formula injection, invalid transitions).
- **Documentation Drafting**: Structuring the initial outlines and Mermaid diagrams for `README.md` and `docs/DESIGN.md`.

---

## 2. How AI Was Used

- Broke the assignment into explicit engineering layers and constraints first (Java 21 target, zero-setup H2 + PostgreSQL portability, Flyway, RFC 7807 `ProblemDetail`, soft delete with reusable email, optimistic locking, layered tests).
- Used AI iteratively per layer (schema/entities → specifications/service/API → UI → tests → verification) rather than asking for a single giant code dump.
- Reviewed generated code for security issues (SQL injection, `javascript:` URL XSS, `innerHTML` usage, CSV formula injection, sort-field injection, stack trace leakage).
- Executed the real Maven build and full JUnit 5 test suite after generation, inspecting actual SQL emitted by Hibernate and actual HTTP responses.

---

## 3. How Output Was Validated

1. **Automated Test Suite (`mvn test`)**:
   - **Domain Unit Tests** (`CandidateStatusTest`): Verified allowed, idempotent, reopened, and forbidden state transitions.
   - **Service Unit Tests** (`CandidateServiceTest`): Verified normalization, duplicate email detection, invalid status transitions, optimistic-locking conflicts, soft-delete epoch marking, inverted filter ranges, disallowed sort fields, and oversized page sizes.
   - **Repository Tests** (`CandidateRepositoryTest`): Ran against real Flyway migrations and H2 in PostgreSQL mode to confirm Hibernate-generated SQL for `EXISTS` skill subqueries, `ALL`/`ANY` modes, wildcard escaping (`%`, `_`), and soft-delete exclusion.
   - **Controller Tests** (`CandidateControllerTest`): Verified Jakarta Bean Validation field-error maps, unknown JSON property rejection, `404`/`400` `ProblemDetail` payloads, `X-Request-Id` header, and CSV formula-injection neutralization.
   - **End-to-End Integration Test** (`CandidateIntegrationTest`): Exercised the complete HTTP → Service → JPA → DB lifecycle (create, duplicate check, multi-criteria search, invalid/valid status transition, stale/current version update, notes, stats, soft delete, and email re-creation).
2. **Static Inspection & Build Verification**:
   - Compiled with `--release 21` on JDK 25 and packaged the executable JAR.
   - Started the running application and smoke-tested live REST endpoints, OpenAPI docs (`/v3/api-docs`), Actuator health (`/actuator/health`), and static UI delivery.

---

## 4. Concrete Changes Made to AI-Generated Output

During review and testing, several real issues were caught and fixed:

1. **Query Parameter Mismatch in Integration Test**: The initial `CandidateIntegrationTest` sent `.param("maxSalary", "60000")`, while `CandidateController` expects `maxExpectedSalary`. Fixed to `maxExpectedSalary` before the test run.
2. **Hibernate First-Level Cache Hiding Soft-Delete Restriction**: `CandidateRepositoryTest.softDeletedCandidateIsExcludedAndEmailCanBeReused` initially failed because `findById()` inside the same `@DataJpaTest` transaction returned the still-cached entity from Hibernate's L1 cache rather than executing SQL with `@SQLRestriction("deleted_at IS NULL")`. Added `entityManager.clear()` after `saveAndFlush()` so the test genuinely verifies the database restriction.
3. **Cross-Test Database Pollution (Order-Dependent Flakiness)**: `CandidateRepositoryTest.freeTextSearchMatchesNameCompanyAndSkills` initially failed because `CandidateIntegrationTest` ran earlier against the same shared `jdbc:h2:mem:candidates_test;DB_CLOSE_DELAY=-1` database and left a `Kafka`-skilled candidate behind. Isolated both test suites with distinct in-memory database URLs via `@TestPropertySource` so every test class is 100% deterministic regardless of execution order.
4. **Preventing Duplicate Rows & Bad Pagination Counts in Skill Filtering**: Instead of a naive `JOIN` on `candidate_skills` (which duplicates candidates matching multiple skills and requires `DISTINCT` workarounds for `COUNT(*)`), switched `CandidateSpecifications` to correlated `EXISTS` subqueries.
5. **Defensive Security Hardening**: Added explicit `fail-on-unknown-properties: true`, sort-field allowlisting, `http`/`https`-only URL validation, `textContent`-based DOM rendering (zero unsafe `innerHTML`), and CSV formula-injection neutralization.

---

## 5. AI Recommendations Intentionally Rejected (and Why)

| Rejected Suggestion | Reason for Rejecting |
| --- | --- |
| **Use Lombok (`@Data`, `@Builder`)** | Adds annotation-processor compatibility risk on newer JDKs (this machine runs JDK 25) and `@Data` generates unsafe `equals`/`hashCode` for JPA entities. Plain Java classes + Java `record` DTOs are simpler, safer, and easier to read. |
| **Add Microservices, Kafka & Elasticsearch now** | Premature complexity for a single-application assignment. A clean modular monolith with Flyway and `CandidateSpecifications` meets all requirements today while keeping a clean migration path documented in `docs/DESIGN.md`. |
| **Add a Full React/Vue + Vite Build Pipeline** | Introduces `node_modules` bloat and a second build toolchain for evaluators. A lightweight ES2022 HTML/CSS/JS UI served directly from `src/main/resources/static/` runs immediately with a single command while still demonstrating full-stack usability. |
| **PostgreSQL-only Partial Unique Index (`WHERE deleted_at IS NULL`)** | Breaks local H2 portability. Using a composite `UNIQUE (email, deleted_epoch)` constraint (`0` for active rows, epoch ms on soft delete) works identically across H2, PostgreSQL, and MySQL. |
| **Full Spring Security Login Wall** | Adds friction for reviewers trying to test the API, Swagger UI, and web interface immediately. Baseline HTTP security headers and injection/validation defenses are implemented directly, and OAuth2/JWT + RBAC + PostgreSQL RLS are detailed for production in `docs/DESIGN.md`. |
