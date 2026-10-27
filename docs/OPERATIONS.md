# Local operation and configuration

## Requirements and startup

Docker with Compose is sufficient for runtime. `docker compose up --build` builds a Java 21 JAR, starts PostgreSQL/Redis, waits for dependency health and runs Flyway plus demo fixtures. Open `http://localhost:8080`. The application container uses a non-root user, drops Linux capabilities and only binds on 127.0.0.1. PostgreSQL and Redis are not exposed on host ports.

`docker compose ps` shows service state. `docker compose logs app` shows structured JSON application logs. `docker compose stop` stops this project's services without removing its database volume. Avoid deleting volumes containing data you want to keep.

The default Compose project is `link-tracker`. A separate test instance can be named with `docker compose -p NAME ...`; use a different host PORT and matching PUBLIC_URL if another instance is running. Always include that project name for later stop/start commands.

## Environment

| Variable | Default / requirement | Meaning |
|---|---|---|
| PORT | 8080 | Host port in Compose; application container remains 8080 |
| PUBLIC_URL | http://localhost:8080 | Trusted origin used for short URLs; must match the host port |
| ALLOWED_HOSTS | example.com | Comma-separated exact HTTPS destination hosts |
| DATABASE_URL | JDBC localhost URL outside Compose | JDBC PostgreSQL connection |
| DATABASE_USER | linktracker | Database account |
| DATABASE_PASSWORD | Required directly; fictional local default in Compose | Database password |
| REDIS_HOST / REDIS_PORT | localhost / 6379; Compose host redis | Optional cache connection |
| JWT_SECRET | Required directly; fictional local default in Compose | At least 32 bytes, HS256 signing key |
| SECURE_COOKIES | true; false in demo | Secure on access and CSRF cookies |
| SPRING_PROFILES_ACTIVE | Compose sets demo | Enables seed/local HTTP behavior |
| DEMO_PASSWORD | Required under demo; Compose sets DemoLink2026! | Initial local admin password, at least 12 characters |
| CLICK_CAPACITY | 10000 | Local queue capacity, 1–1,000,000 |
| CLICK_FLUSH_MS | 1000 | Scheduled interval, 100–60,000 ms |
| LOGIN_LIMIT | 10 | Requests per remote address per minute |
| REDIRECT_LIMIT | 300 | Requests per remote address per minute |

Copy `.env.example` to `.env` for local changes; it is ignored by Git. Never use demonstration values on a network deployment. Outside demo, startup rejects the demo JWT key, insecure cookies and non-HTTPS PUBLIC_URL. Demo seeding is disabled. There is no production-user provisioning endpoint in this slice; production operations are outside the acceptance claim.

A previously seeded email retains its BCrypt hash; changing DEMO_PASSWORD only affects a newly created account. Likewise, seed conflict handling preserves user changes to fixture links. Use a separate Compose project/volume for a clean demo instead of resetting an existing database. Fixture event dates are fixed at first initialization; choose that date range when exploring an older volume.

## Failure exercises

```sh
docker compose stop redis
# Open a short URL: it should still return 302 using PostgreSQL.
docker compose start --wait redis
```

Use `python3 scripts/smoke.py --redis-outage` to automate the complete exercise and restoration. Do not stop unrelated containers. Redis is ephemeral and is not responsible for click delivery.

When PostgreSQL is unavailable, a valid cached link can redirect until its five-second TTL expires. After that, redirects return 503; creating links and fetching reports also require PostgreSQL. Queued writes retry and may eventually be discarded. Health reflects required database availability. No failover database or durable-event guarantee is implemented.

## Metrics and logs

Authenticated `/actuator/metrics` exposes JVM/HTTP/data-source metrics and:

- `link.cache.hits`, `link.cache.misses`
- `link.cache.failures`, tag `operation=read|write|invalidate`
- `link.click.queued` (queued items; excludes retained worker batch)
- `link.click.persisted` (successfully acknowledged batch events)
- `link.click.write_failures`
- `link.click.dropped`, tag `reason=queue_full|retry_exhausted|shutdown_timeout`
- `requests.rate_limited`

Meters are registered lazily and may not appear before an event. Queue and rate-limit metrics are per-process and reset on restart. Row deduplication is authoritative; an acknowledged replay may contribute to processed-event telemetry without adding a row. Structured warning messages name operations/reasons without tokens, passwords, URLs or request bodies. High traffic during a cache outage can create many warnings; production log sampling is future hardening.

## Shutdown, persistence and maintenance

Compose gives the app 12 seconds; Spring graceful shutdown has an eight-second phase timeout. The click collector attempts to drain for five seconds, with database timeouts. This improves normal shutdown but cannot prevent loss during forced termination or resource exhaustion.

Apply new schema only through Flyway migrations. No retention/archival job, backup scheduler or partition rotation is provided. Add these only when evolving the full project; document recovery and test migrations before operational use. Logs and event timestamps should be handled in UTC.

## Troubleshooting

- Port busy: change PORT and PUBLIC_URL together in `.env`, then recreate the app service.
- Docker not reachable: start Docker and inspect `docker info`.
- Login rejects the documented password: an older volume may contain a different initial password; use the corresponding value or a new isolated demo project.
- CSRF 403: a non-browser client must load `/app` after login to obtain the new cookie/rendered token. Keep cookies and rendered tokens together; do not reuse the pre-login token or disable CSRF. The included browser and smoke client implement this lifecycle.
- Session expired: sign in again. Tokens last 15 minutes and have no refresh flow.
- Recently disabled URL still redirects: allow five seconds and ensure a proxy/browser is not caching outside the app contract.
- Zero recent clicks: wait for the batch worker and refresh; check dropped/write-failure metrics. HEAD does not count.
- Redis unavailable: redirects should continue; database loss is a different failure with a different limit.
