# Link Tracker First Delivery Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deliver the approved local link-tracking demonstration and preserve the complete evolution scope.

**Architecture:** One Java application serves a same-origin Thymeleaf UI and JSON API. PostgreSQL owns users, links, audit and clicks; Redis is an optional five-second cache. A bounded in-process worker batches click inserts independently of Redis.

**Tech Stack:** Java 21, Spring Boot 3.5.16, Maven, JDBC, PostgreSQL 16, Redis 7, Spring Security JWT, Bucket4j, Thymeleaf, Flyway, Testcontainers/JUnit.

**Spec:** docs/superpowers/specs/2026-10-27-link-tracker-design.md; docs/PROJECT_SCOPE.md and user-requested visual/IP rules.

## Global Constraints

Independent code and synthetic examples only; no private-system references. HTTPS destinations and exact normalized host matching. Base62 eight-character codes. Five-second cache staleness; no-store 302. JWT cookie, CSRF, 15-minute expiry, environment secrets. UTC daily series with exclusive end and maximum 90 days. Complete docs and reusable real desktop/mobile images. Keep local; no publication.

## Review Focus

- Encoded queries, duplicate UTM keys and fragments must survive correctly (task 1 tests).
- Expiry/deactivation and Redis outage must not serve an invalid or indefinitely stale redirect (task 4 tests).
- Anonymous, forged workspace and CSRF-less mutations must not change state (tasks 2/3 integration tests).
- Queue overload, retry and duplicate event replay must not invent counts or block redirects (task 5 tests).
- Form validation, zero data, date boundaries and expired login must be understandable in the real interface (tasks 5/6 checks).

### Task 1: Executable foundation and URL policy

**Files:** pom.xml, src/main/java/dev/linktracker/LinkTrackerApplication.java, config/AppProperties.java, links/DestinationPolicy.java, links/CodeGenerator.java, src/main/resources/application.yaml, db/migration/V1__initial_schema.sql; tests links/DestinationPolicyTest.java and links/CodeGeneratorTest.java; Dockerfile, compose.yaml, .env.example.
**Interfaces:** DestinationPolicy.build(String destination, String source, String medium, String campaign): String; validate(String): void. CodeGenerator.next(): String. AppProperties binds configured host/public URL/security/queue limits.
- [ ] Write URL tests for exact host, HTTPS, credentials, encoding, existing query, fragments and duplicate UTM replacement; run and observe RED with skeletal methods.
- [ ] Implement URI construction/validation and random code generation; run `./mvnw test -Dtest=DestinationPolicyTest,CodeGeneratorTest` (PASS).
- [ ] Add schema and runtime configuration; commit `build: bootstrap application and destination policy`.

### Task 2: Authentication and operational safety

**Files:** auth/AuthController.java, auth/AccountRepository.java, config/SecurityConfig.java, config/RateLimitFilter.java, config/DemoSeed.java; tests ApplicationIT.java.
**Interfaces:** JWT subject is user UUID; workspace is resolved from current persisted account. JSON login/logout/me and GET /login; cookie lt_access.
- [ ] Write HTTP tests for anonymous mutations, CSRF, valid/invalid credentials, cookie flags and invalid tokens; run integration test RED (404/login missing).
- [ ] Implement security, BCrypt, 15-minute JWT, profiles and idempotent seed; run `./mvnw verify` (PASS).
- [ ] Commit `feat: add cookie authentication and request protection`.

### Task 3: Link administration and redirect

**Files:** links/LinkRepository.java, links/LinkService.java, links/LinkController.java, links/LinkRecord.java, config/ApiErrors.java; extend ApplicationIT.java.
**Interfaces:** POST/GET /api/links, PATCH /api/links/{id} with active=false, GET /{code}; /api/links list returns page/size/total/items; record includes shortUrl and count.
- [ ] Write HTTP tests creating/retrieving/deactivating links, forged workspace payload, foreign workspace access, 404/410, HEAD and invalid URLs; run RED.
- [ ] Implement scoped JDBC queries, transaction/audit, bounded unique-code retry, 302/no-store and input bounds; run `./mvnw verify` (PASS).
- [ ] Commit `feat: create and resolve tracked links`.

### Task 4: Optional Redis cache

**Files:** links/LinkCache.java; update LinkService; ApplicationIT.java Redis outage/TTL tests.
**Interfaces:** find by code caches serialized LinkRecord for at most five seconds; failures fall back to database; after mutation invalidation happens after commit.
- [ ] Write outage and stale deactivation/expiry tests, run RED.
- [ ] Implement bounded Redis timeouts and cache failures, verify fresh and cached paths; run `./mvnw verify` (PASS).
- [ ] Commit `feat: tolerate cache outages during redirects`.

### Task 5: Click collection, statistics and panel

**Files:** clicks/ClickCollector.java, clicks/ClickStore.java, links/StatsService.java, web/PageController.java, templates/login.html and app.html, static/app.css and app.js; ClickCollectorTest.java and ApplicationIT.java.
**Interfaces:** record(UUID linkId) never blocks redirect; bounded worker retries a retained batch, event UUID unique. GET stats returns link/from/to/total/days(date,clicks); daily values include zeros.
- [ ] Write tests for queue overflow, database failure/retry, duplicate events, GET vs HEAD, UTC/exclusive boundaries, zero fill and invalid range; observe RED.
- [ ] Implement worker, gauges/counters, SQL grouping and UI. Panel displays create form, paged list, copy/deactivate, selected-link chart and clear error/empty states.
- [ ] Run `./mvnw verify` (PASS), exercise real UI; commit `feat: add asynchronous analytics and administration panel`.

### Task 6: Delivery evidence and complete documentation

**Files:** README.md, docs/ARCHITECTURE.md, API.md, OPERATIONS.md, SECURITY.md, TESTING.md, DECISIONS.md, screenshots/README.md and PNGs, .github/workflows/ci.yml, LICENSE, scripts/smoke.py.
**Interfaces:** `docker compose up --build`, `./mvnw verify`, documented localhost URL and demo-only credentials.
- [ ] Run fresh Compose project/volume flow without touching unrelated resources; smoke login/create/302/stats and Redis-off path; expected exit 0.
- [ ] Capture real desktop/mobile login/panel/stats/validation states and inspect images. Record capture dimensions/scenarios and commands.
- [ ] Complete API/error/config/security/operations/test docs, update scope status honestly, run formatting/compile/unit/integration suite and public-content scan.
- [ ] Request independent final review per executing-plans, address significant findings with regression tests; commit `docs: document operation and capture portfolio evidence`.
