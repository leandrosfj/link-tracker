# Implementation record

Plan: docs/superpowers/plans/2026-10-27-first-delivery.md

- User approved the initial slice and requested preservation of the full scope, complete docs, reusable frontend screenshots and an IP-exposure rule.
- Workspace: new standalone repository on feat/first-test; no existing files, branches or production system modified.
- Execution: inline, with a fresh reviewer at the end.
- Pre-flight: auth subject/account lookup supplies workspace scoping to link queries; link IDs feed click events; stats verifies link scope before aggregation. No conflicting interfaces found.
- Ruling: use Spring JDBC for the small first delivery instead of adding ORM/mapping layers. This keeps queries explicit; the full scope preserves the original technology options. Cost: a future JPA decision may require repository changes.
- Visual direction: cool paper (#f7f9fc), ink navy (#17283f), slate (#63758c), cobalt (#275bd8), line (#dce4ee), teal (#147d76). System sans for usability, serif only for the product title. Left-aligned workspace with a link ledger and contextual analytics, not a grid of decorative metric cards. Responsive stacked mobile layout, accessible contrast/focus and no external font/CDN dependency.

- Authentication checks caught the resource-server DSL exempting cookie bearer requests from CSRF. Using the standard Spring bearer authentication filter directly preserves CSRF enforcement; the regression test covers logout without a token.

## Checkpoint for VS Code — 2026-10-27

- Tasks 1–4 implemented; latest complete Java suite passes 34 tests. Cache outage, TTL and expiry checks pass after correcting the Testcontainers cleanup to leave the last-test Redis stopped for framework cleanup.
- Task 5 backend/queue/stats and UI exist; real-browser CSRF lifecycle bug remains. Four real screenshots captured, not yet visually reviewed.
- Task 6 documentation/CI/smoke/browser scripts drafted; final gallery, browser acceptance, smoke outage, whole-change review and publication scan pending.
- User explicitly requested saving current status and switching to Codex in VS Code. Implementation stopped; HANDOFF.md contains concrete evidence and next actions.
- No remote, publication, PR, profile or professional-network changes performed.

## Resume and CSRF correction — 2026-10-27

- Confirmed the active chain contained SessionManagementFilter; its session CSRF strategy cleared the cookie during ordinary JWT authentication. A real-cookie regression reproduced the failure.
- Ruling: keep CSRF enforcement and cookie repository, suppress session-driven CSRF rotation for per-request JWT verification, and rotate explicitly at successful login/logout. Clients load a newly rendered page after the transition. Cost: any future authentication endpoint must preserve this explicit lifecycle.
- Added CsrfFlowIT in an independent Spring context so synthetic `.with(csrf())` helpers from ApplicationIT cannot replace its real cookie repository. The test checks token rotation, rejected pre-login token, repeated reads, create/PATCH, CSRF-less logout rejection and cleared cookies.
- Full Java gate now passes 35 tests. Browser and visual acceptance are being completed against a new default Compose project; the earlier demo stack/volume is preserved and stopped.

## Independent review corrections

- Reviewer found encoded-path rate-limit bypass (P1), stale/failed statistics rendering and older-response races (P2), and a zero click count in mutation responses (originally P3).
- Ruling: treat the mutation response count as a data-correctness issue (P2 for API consumers), because the same LinkView must not contradict persisted history. Added a regression rather than retaining a knowingly false count.
- Each issue was reproduced RED before changes: encoded login remained 401 past the limit instead of 429, unit encoded paths bypassed the bucket, PATCH returned 0 instead of persisted 1, and browser tests retained prior data / accepted an older period response.
- Normalized routing paths for authentication and rate limits; stats clear while loading/failed and apply only the latest request; PATCH queries the persisted count. Final verification pending.

- An expanded integration run exposed the distinction between JDBC write failures and transaction-start failures. Added a RED regression for CannotCreateTransactionException and included transaction exceptions in the same bounded retry policy. Test application contexts now close before their Testcontainers dependencies, avoiding scheduled workers outliving their disposable database.

## Local acceptance complete

- Final Java gate: 38 tests, zero failures/errors/skips. Browser: 6/6 desktop/mobile checks. Docker clean start and Redis-off smoke passed. Gallery: 14 original real PNGs from an isolated clean dataset, reviewed and cataloged.
- Independent review findings were fixed with RED→GREEN regressions. No deferred minor remains from that review; the API-count finding was handled as data correctness. Full roadmap features remain deferred by the approved slice.
- No hosted CI, load result or publication is claimed. All changes stay local.
