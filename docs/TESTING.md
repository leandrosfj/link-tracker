# Tests and evidence

## Java checks

```sh
./mvnw verify
```

Requires Java 21, Docker and network access for first-time dependency/image downloads. Spotless checks Java formatting; Maven compiles; Surefire runs unit tests; Failsafe runs `ApplicationIT` with real PostgreSQL 16 and Redis 7 containers. Testcontainers owns these disposable resources; it does not connect to the Compose database.

`./mvnw test` runs unit tests only. `./mvnw spotless:apply` applies formatting. Integration failures do not mean unit-only output is sufficient evidence; run verify for the complete gate.

## Covered behavior

- Exact HTTPS host validation, lookalikes, embedded credentials, disallowed ports/control sequences, existing/duplicate/encoded UTM keys, query encoding and fragments.
- Eight-character base62 generation.
- Login cookie flags, signature rejection, anonymous access, CSRF on both login/logout and protected mutations, persisted account lookup and hidden health/metrics details.
- Rate limits by remote IP, with forwarded headers unable to change the bucket.
- Workspace-scoped listing/mutation/statistics; injected workspace IDs and unknown fields rejected.
- Link creation, audit transaction effects, no-store 302, deactivation, expiry and 404/410 semantics.
- Real Redis cache population/TTL, expiry inside cached data and stale-entry expiry.
- Real Redis stopped: cached and uncached redirects still work; health does not fail because Redis is optional. This is the last integration test; Testcontainers cleans up the stopped service.
- Queue overflow telemetry, retained-batch retries and permanent-failure drops.
- Event-ID replay inserts once; HEAD does not count; successful GET does.
- UTC grouping, exclusive end, zero-filled dates and invalid ranges.
- Invalid session cookies do not break public login/assets/redirects.

## Compose smoke test

With the local stack running:

```sh
python3 scripts/smoke.py --redis-outage
```

The Python standard-library client reads the real rendered CSRF token, retains cookies, signs in, creates a link, checks HEAD/GET/Location, polls persisted statistics, exercises Redis unavailability, deactivates and checks 410. It restores Redis even if the outage assertion fails. Use `--base-url` / `--compose-project` for an isolated instance. The test creates synthetic rows and intentionally leaves an audited inactive link.

## Browser checks and screenshot generation

```sh
npm ci
npx playwright install chromium
npm run test:e2e
npm run screenshots
```

Node dependencies are only for optional browser checks; the Java app does not need Node at runtime. Chromium runs in a fresh test profile, not a personal browser profile. `BASE_URL` and `DEMO_PASSWORD` can target a chosen local instance.

The same real flow runs at 1440×1080 desktop and 390×844 mobile, scale factor 2. It signs in, reads the seeded chart, rejects an unapproved host, creates a link, records two real local redirect requests, checks the count, confirms deactivation and signs out. It also checks horizontal overflow and uncaught page errors. These are real-browser tests of this implementation, not broad cross-browser certification. Tests create small synthetic fixtures; repeated runs add inactive test links, so use a new Compose project for a pristine gallery.

## CI

`.github/workflows/ci.yml` configures Java checks and a separate Compose/browser exercise. Docker is provided by the GitHub runner. The first hosted run passed on the 2026-10-31 private backup snapshot; its exact commit and run are recorded below. Screenshot capture is optional locally; failure images are uploaded by CI for debugging.

## Recorded verification

Local acceptance on 2026-10-27:

| Check | Actual result |
|---|---|
| `./mvnw -q spotless:apply verify` | Exit 0; 38 tests; zero failures/errors/skips; formatting, compilation and package passed |
| Java breakdown | 15 main integrations + 2 real-CSRF/routing integrations + 21 unit/parameterized cases |
| `docker compose up -d --build --wait` with a new project/volume | Exit 0; app, PostgreSQL and Redis healthy |
| `python3 scripts/smoke.py --redis-outage` | Exit 0; login, HEAD/302, persisted clicks, Redis stopped, deactivation and logout passed |
| `npm run test:e2e` / final capture run | 6/6 Chromium checks passed, desktop and mobile |
| Screenshot capture | 14 actual PNG files, dimensions cataloged and visually checked |
| Independent review | Three issues reproduced and corrected, plus a transaction-start failure regression; details in REVIEW.md |
| Public-content scan | No restricted source references or secret-shaped values found in the inspected Git history; no tracked env/key/dump files |

The browser suite additionally injects a failed metrics request and delays a real response to verify that a selected link never displays another link's old values and an older date-range response cannot replace the latest one. These fault-injection tests do not create portfolio screenshots or simulate claimed product data.

`CsrfFlowIT` uses real rendered masked tokens and cookies in its own Spring context, without synthetic CSRF helpers. It verifies login/logout rotation, preservation across requests, rejected stale tokens, required CSRF and a real MVC encoded-login rate-limit regression. Unit checks also cover encoded redirect rate limits. Spring manages test container lifecycle; contexts close with their database still available.

The final gallery uses an isolated Compose project on port 18080 so earlier smoke/test rows do not clutter the reusable captures. The standard demo remains on port 8080. Images show fictional fixtures; they are not measurements of real traffic. A load benchmark remains unexecuted; the first hosted CI result is recorded below.

## Not claimed

No measured load/SLA result, production payment/messaging integration, durable click delivery, exhaustive browser matrix, penetration test, legal/IP certification. Planned work is listed explicitly in [ROADMAP.md](ROADMAP.md).

## Backup review — 2026-10-31

The complete committed history and screenshot originals were pushed to a private repository in the owner's account. Remote commit and per-file Git blob hashes match local source. Git integrity and the targeted history/reference/credential-file scans passed. Scans support review; they do not certify legal ownership or absence of every possible secret.

Local processes, working directories, Docker labels/mounts and application ports were inspected. No application/worker/database for either portfolio demo remains running locally. Persistent volumes and stopped legacy containers were preserved. GitHub Actions jobs run in disposable hosted runners and include Compose teardown.

Fresh `npm audit` on the optional browser-tooling lockfile: zero reported advisories. This does not audit the Java/Maven dependency tree.

### First hosted CI: success

[GitHub Actions run 41264559083](https://github.com/leandrosfj/link-tracker/actions/runs/41264559083) completed successfully on snapshot `6ba7f6486e06e2efb723610a283dc657e4561a0a`. Recorded on 2026-10-31 America/Cuiaba (run timestamps are 2026-11-01 UTC).

The Java job runs `./mvnw -B verify`; the browser job builds a fresh Compose stack, runs the Redis-outage smoke and Chromium acceptance, then tears down Compose. Both jobs succeeded.

The following checkpoint changes only backup/status documentation and project instructions. Its commit message uses `[skip ci]` to avoid rerunning the same unchanged product code merely to record the successful run. The code verification applies to the exact snapshot above.
