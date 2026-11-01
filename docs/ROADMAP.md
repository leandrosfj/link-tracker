# Roadmap and delivery matrix

Status: first delivery verified locally on 2026-10-27: 38 Java tests, 6 browser checks, Redis-off smoke and a 14-image gallery. The full target remains in later stages. Private GitHub backup was authorized and created on 2026-10-31; owner review and public release remain pending. See TESTING.md for hosted CI evidence.

| Capability | First delivery | Full target / next stage |
|---|---|---|
| Administration | One seeded workspace and ADMIN | Workspace CRUD, OPERATOR role and permissions |
| Campaign organization | UTM fields on each link | Campaign, channel and destination entities/CRUD |
| Generation | One HTTPS URL, UTM parameters | Destination strategies, CSV import/export |
| Shortener | Base62, expiry, deactivate, exact host allowlist | Reactivation/editing, short domain per workspace |
| Read path | Redis cache-aside, five-second staleness, PostgreSQL fallback | Tune with measured workload |
| Collection | Bounded local best-effort queue, batch retry/deduplication | Durable queue if required; explicit replay semantics |
| Analytics | Link/day UTC, total events | Campaign/channel/origin/country, top links, CSV |
| Storage | Versioned schema and event index | Monthly event partitions and daily rollups |
| Security | JWT cookie, CSRF, rate limit, audit and same origin | Role matrix and operational hardening |
| Evidence | Desktop/mobile screenshots and manual flow | New screenshots for every new frontend flow |
| Documentation | Run, API, architecture, decisions, security, tests | Keep all docs and status current with changes |
| Delivery | Local Compose and GitHub Actions configuration | Actual remote badge, topics, load test, publication review |

## Stage 1 — first test

- [x] Reproducible Compose, Flyway schema and local demo seed.
- [x] Login, authorization, real-cookie CSRF lifecycle, rate limits and secure defaults.
- [x] Create/list/deactivate links and validate UTM/hosts/expiry.
- [x] Redis fallback proven with Redis stopped.
- [x] Asynchronous click collection, bounded transaction/write retries, deduplication and UTC series.
- [x] Responsive panel, zero-activity view and clear failure handling without stale statistics.
- [x] 38 Java checks, 6 browser checks and clean-start Compose exercise recorded.
- [x] Complete docs and 14 real desktop/mobile PNGs with reproduction catalog.
- [x] Independent code review, regression fixes and public-content scan.

## Stage 2 — organization and permissions

- [ ] Workspace CRUD with tenant isolation tests.
- [ ] ADMIN/OPERATOR permission matrix and tests.
- [ ] Campaign/channel/destination CRUD with cross-workspace foreign-key guarantees.
- [ ] Edit/reactivate links, correct cache invalidation and configurable workspace short domain.
- [ ] Destination Strategy implementations with query/encoding tests.
- [ ] CSV import/output: bounded size, row-level validation and spreadsheet formula-injection protection.

## Stage 3 — analytics

- [ ] Top links, campaign/channel series and CSV export.
- [ ] Origin and country: explicit trusted-proxy/header contract, privacy/retention decisions and no arbitrary browser header trust.
- [ ] Monthly partitions with migration/rotation exercise; indexes by timestamp.
- [ ] Idempotent daily rollups, late event/backfill semantics and reconciliation tests.
- [ ] Decide whether durable events are justified; prove retry/replay/overflow behavior.

## Stage 4 — publication readiness

- [ ] Machine-readable OpenAPI alongside examples.
- [ ] k6 workload, environment, measurements and limitations; no fabricated numbers.
- [ ] Fresh-clone Compose verification, screenshot catalog and docs links reviewed.
- [ ] Private intellectual-property/provenance review; public history/assets/metadata scan.
- [ ] User decides what code to expose and whether to apply public MIT distribution.
- [ ] If authorized: create/publish remote, observe CI, add real badge/description/topics.
- [ ] If requested: pin repository and update profile/project descriptions.

## Private backup checkpoint — 2026-10-31

- [x] Private user-owned GitHub repository, complete history and original screenshot assets backed up; remote blob hashes verified.
- [x] Local services/processes checked and stopped; persistent volumes preserved.
- [ ] Owner reviews the implementation and decides whether to make any material public.
- [x] First hosted CI passed on the original backup snapshot; run and exact commit recorded in TESTING.md.
