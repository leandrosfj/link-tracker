# Independent review and resolution

Review date: 2026-10-27. Scope: first local delivery, code from the initial specification through the CSRF correction. Read-only review by a fresh reviewer; publication, load certification and legal ownership were outside its scope.

| Finding | Resolution and evidence |
|---|---|
| P1: encoded route avoids rate limiting | Use Spring's decoded application path for both rate-limit and authentication route decisions. Unit regression first observed 200 instead of 429; real MVC login first observed 401 instead of the expected rate-limit 429. Both now pass. |
| P2: failed/late stats reuse old data | Clear metrics while loading/failed and apply responses only for the latest request. Browser regressions first preserved previous values / replaced the latest period, then passed on desktop and mobile. |
| Mutation response reported zero clicks | Treated as API data correctness and fixed: PATCH returns persisted count. Integration first observed 0 instead of 1, then passed. |
| Transaction-start failure was outside worker retry catch | Added a reproducer for CannotCreateTransactionException; transaction and JDBC failures now share the bounded retry/drop policy. |

No unresolved critical/important issue from this review remains. A second review was not substituted for regression evidence: every correction was verified by tests, followed by the complete Java/browser/Compose acceptance gates.

The review found no concrete additional issue in URL composition, UTM replacement, fragments, workspace scope, CSRF, cached expiry, Redis fallback, event replay, UTC aggregation or idempotent seed. That is a bounded review result, not a security or IP certification. The full roadmap remains intentionally deferred.
