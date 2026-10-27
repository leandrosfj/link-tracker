# Project scope

This document preserves the complete target independently of the first delivery. It is a public, independently designed campaign tracking demonstration for creators, digital products and online shops. Status is tracked in [ROADMAP.md](ROADMAP.md); an unchecked feature is not a claim of implementation.

## Full target

1. Authenticated administration: JWT in HttpOnly cookies, ADMIN and OPERATOR roles, workspace, campaign, channel and destination CRUD; authorization scoped to the authenticated workspace.
2. Link generation: destination strategies for UTM/query construction, single generation and CSV batch input/output; reproducible synthetic examples.
3. Shortener: random base62 codes, configurable short domain per workspace, exact destination host allowlist, expiration, activation and deactivation, and protection against arbitrary redirects.
4. Read path: Redis cache-aside, bounded timeouts, PostgreSQL fallback when Redis fails, explicit invalidation/staleness contract, HTTP 302 and appropriate cache headers.
5. Asynchronous clicks: bounded background collection and batch writes; daily aggregation by link, campaign, channel, date, origin and country from trusted headers. Document loss/durability and retry guarantees; do not imply unique people or exactly-once delivery.
6. Reporting: daily time series, top links and CSV export. Preserve UTC boundaries and distinguish zero from missing data.
7. Security: server-side validation, Bucket4j rate limits, same-origin or restricted CORS, security headers, mutation audit, environment-based secrets, CSRF protection for cookie authentication, safe logs and operational endpoints.
8. Frontend: a usable lightweight administration interface, responsive and keyboard accessible. Provide real screenshots of key screens and important states, on desktop and mobile.

## Target data model

workspaces, users, campaigns, channels, destinations (allowed hosts), links (code/type/UTM/status/expiry), click_events (eventually monthly partitions), click_daily_rollups and audit_log. All schema changes use versioned Flyway migrations. Relational links must not permit crossing workspace boundaries.

## Technology direction

Java 21, Spring Boot 3, PostgreSQL 16, Redis/Lettuce, Flyway, Bean Validation, Spring Security, Actuator, Bucket4j, Maven, Testcontainers, JUnit 5, Docker Compose and GitHub Actions. Thymeleaf is the first frontend. The first delivery uses Spring JDBC for explicit, small queries; JPA, MapStruct, Spring Cache and springdoc are target options from the original technical direction, not dependencies to add without a concrete need. Future API documentation should include machine-readable OpenAPI.

## First delivery

One synthetic workspace and one ADMIN; create/list/deactivate tracked links; exact configured destination hosts; secure login; five-second cache TTL with database fallback; bounded in-process click queue and daily statistics; same-origin Thymeleaf UI; migrations, demo seed, tests, local operation and CI configuration. [Approved design](superpowers/specs/2026-10-27-link-tracker-design.md).

## Quality requirements for every stage

- English README with a collapsible Brazilian Portuguese overview; problem, demonstrated skills, Mermaid architecture, decisions/trade-offs, Docker execution, tests, images and short roadmap.
- MIT only for independently authored material intended for reuse. Publication is a separate decision; a public permissive license allows reuse of that code.
- Unit and integration tests; CI lint/format, compile and tests; real workflow badge only after a remote exists.
- Synthetic, reproducible seed; no credentials except unmistakably local demo values. Ignore env files, keys and dumps.
- Structured JSON logs, healthcheck and basic metrics. Never log tokens, passwords or full request bodies.
- Small descriptive English commits; descriptive repository name, summary and topics at publication.
- Complete usage, architecture/data, API examples, security, operations, testing and evolution documentation. Document limitations honestly.
- Reusable, unaltered real PNG screenshots at desktop/mobile sizes, meaningful states, catalog with viewport/scenario/reproduction steps. No sensitive content or invented functionality.
- A private provenance/exposure review precedes publication. Public material teaches common engineering patterns and synthetic business behavior, never proprietary differentiators or private contracts. Do not put private source mappings or the private portfolio inventory into this repository.

## Acceptance for the full target

All eight capability groups above are implemented and tested; CSV and workspace boundaries are covered; cache failure does not break redirects; click consistency guarantees match documentation; partition/rollup migrations are exercised; a documented k6 exercise reports measured, contextual results; CI is observed green; the selected screenshot gallery is reviewed. Profile pinning and professional-profile updates happen only when explicitly requested.
