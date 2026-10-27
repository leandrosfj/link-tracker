# Roadmap and delivery matrix

Status: first delivery in progress; paused for editor handoff on 2026-10-27. Java suite is green (34 tests), but real browser mutations have a CSRF lifecycle bug. See [HANDOFF.md](../HANDOFF.md). Checked boxes mean verified implementation, not design intent.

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
- [ ] Login, authorization, CSRF, rate limits and secure defaults — implemented; real-browser CSRF lifecycle fix pending.
- [x] Create/list/deactivate links and validate UTM/hosts/expiry.
- [x] Redis fallback proven with Redis stopped.
- [x] Asynchronous click collection, retry/deduplication and UTC series.
- [ ] Responsive panel and usable failure/empty states — implemented; browser acceptance pending.
- [ ] Unit/integration checks pass and Compose clean-start exercise recorded.
- [ ] Complete docs and real desktop/mobile screenshot gallery.
- [ ] Whole-change review and confidentiality scan.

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
