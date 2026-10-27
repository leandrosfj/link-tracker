# Architecture and data

## Boundaries

One Spring Boot process serves HTML, static assets and JSON. PostgreSQL is authoritative; Redis only holds short-lived link snapshots. The click worker shares the process but persists independently of the redirect request. Packages follow business responsibility: `auth`, `links`, `clicks`, `web`, `config`.

```mermaid
sequenceDiagram
    actor Visitor
    participant API as Redirect controller
    participant Cache as Redis
    participant DB as PostgreSQL
    participant Queue as Local queue
    Visitor->>API: GET /code
    API->>Cache: GET link snapshot (150 ms command timeout)
    alt Cache miss, malformed entry or unavailable
      API->>DB: Find link by unique code
      DB-->>API: Link configuration
      API->>Cache: SET snapshot, TTL 5 seconds (best effort)
    end
    API->>API: Check active, expiry and current host allowlist
    API->>Queue: Nonblocking offer of UUID click event
    API-->>Visitor: 302 + Location + Cache-Control: no-store
    Note over Queue,DB: Scheduled worker writes batches independently
    Queue->>DB: Batch INSERT, ON CONFLICT(event_id) DO NOTHING
```

HEAD uses the same resolution and headers without recording an event. Unknown codes are 404; inactive/expired/now-disallowed destinations are 410. Invalid and expired authentication cookies do not interfere with public redirects or the login page.

## Schema

```mermaid
erDiagram
    workspaces ||--o{ users : contains
    workspaces ||--o{ links : owns
    users ||--o{ audit_log : performs
    links ||--o{ audit_log : records
    links ||--o{ click_events : receives
    workspaces {
        uuid id PK
        varchar name
        timestamptz created_at
    }
    users {
        uuid id PK
        uuid workspace_id FK
        varchar email UK
        varchar password_hash
        varchar role
    }
    links {
        uuid id PK
        uuid workspace_id FK
        varchar code UK
        varchar name
        varchar destination_url
        boolean active
        timestamptz expires_at
    }
    click_events {
        uuid event_id PK
        uuid link_id FK
        timestamptz occurred_at
    }
    audit_log {
        uuid id PK
        uuid actor_id FK
        uuid link_id FK
        varchar action
        timestamptz occurred_at
    }
```

Links additionally store `utm_source`, `utm_medium`, `utm_campaign`, `created_at` and `updated_at`. User email is unique; role is constrained to ADMIN for this slice. Link code is unique and constrained to eight base62 characters. The workspace/creation index supports scoped pagination; the click link/timestamp index supports daily ranges. Foreign keys do not cascade away analytic history.

`V1__initial_schema.sql` creates the first schema. Flyway runs at application startup and records its checksums. Never modify an applied migration; add `V2__...sql` for evolution. Demo fixtures live separately in `demo/seed.sql`, loaded only under the `demo` profile.

## Authentication and scoping

JWT subject is a user UUID. Every administrative operation looks up the persisted account and obtains its workspace on the server. Client payloads cannot provide a workspace ID; unknown JSON fields are rejected. Missing or foreign links return the same 404 for administration and statistics. The workspace isolation is application-enforced SQL, not PostgreSQL RLS. The public short code intentionally acts as a public link locator.

CSRF is enforced for login/logout and administrative mutations. Login clears the pre-login CSRF cookie; `/app` issues a fresh cookie and masked token. Stateless request authentication does not rotate this pair. Logout clears it again, and `/login` issues the next pre-login token. This lifecycle avoids treating each JWT verification as a new interactive login.

## Transactions and invalidation

Creation and mutation audits share a transaction with the link change. Code collisions use `ON CONFLICT(code) DO NOTHING` and at most five allocation attempts, avoiding an aborted-transaction retry. Deactivation invalidates the cache only after a successful commit. Invalidation failure is tolerated; five seconds is the maximum intended stale window per cache write. There is no negative caching.

An active snapshot is still checked against expiry and the current allowlist for every redirect. Cache data does not authorize a destination by itself. Redis connection/command timeouts are 150 ms; reads and writes can each spend that timeout during an outage. PostgreSQL access has a two-second connection/query/socket budget, subject to driver/OS behavior; this is not a measured end-to-end latency guarantee.

## Click delivery semantics

The request thread offers an event to an `ArrayBlockingQueue` and does not wait for insertion. Capacity defaults to 10,000 events. The scheduled worker drains at most 200 per batch, retains a failed batch before consuming new events and makes at most three write attempts. Retries use a 250/500 ms minimum backoff, additionally limited by the configured scheduling interval. Event UUID uniqueness makes replay idempotent at storage.

A queue-full event or permanently failed batch is dropped and counted. A graceful shutdown attempts to drain for five seconds, within the application's shutdown window; an abrupt process loss destroys queued/in-flight events. This is best-effort collection, not a durable queue and not exactly-once delivery. Repeated visitor requests create separate events. Only GET producing a valid redirect is counted; crawlers and bots may count too.

## Daily statistics

All timestamps use `timestamptz`. SQL explicitly groups `occurred_at AT TIME ZONE 'UTC'`; from is inclusive and to is exclusive. The API accepts 1–90 days and fills absent dates with numeric zero. The browser shows an inclusive “Through” date and adds one UTC day when forming the API request. No per-user tracking, country/origin analysis, persisted rollup or partitioning is claimed in this slice.

## Fixtures

`demo` creates Studio Demo and `admin@example.com`, three synthetic links, and seven days of illustrative event rows. IDs/codes/counts are deterministic. Dates are anchored on first initialization; `ON CONFLICT` makes startup idempotent and preserves earlier event dates and user-created data. A later restart does not update an existing password or reactivate links. Seed values illustrate the UI and are not measured traffic.
