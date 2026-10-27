# Technical decisions

## One deployable application

A server-rendered frontend shares origin and security with its API. This avoids a second build/deployment and cross-origin credential handling for a small first delivery. The browser chart uses SVG rather than a chart framework; its numeric data is also available as an accessible table.

## JDBC for the first slice

Spring JDBC keeps five-table queries explicit, with parameterized statements and transactions. It avoids an ORM/mapping layer before the domain needs it. The complete technical direction preserves JPA/MapStruct as options; changing data access later is a measured decision, not a claim that one approach is universally better.

## Redis fails open; PostgreSQL does not disappear

Caching is optional for redirect availability. Every Redis operation is bounded and failures fall back to the database. Database failure still matters: a cache snapshot lasts only five seconds. There is no availability promise that ignores this limit.

## Five-second stale window

After-commit invalidation prevents exposing an uncommitted change, while TTL bounds failed invalidation. The cost is explicitly delayed deactivation. Expiry is checked independently of TTL, and destinations are revalidated against the current allowlist. If immediate revocation becomes a requirement, revise the consistency strategy rather than silently making a stronger claim.

## Local analytics queue

An in-process bounded queue makes the first demo runnable without a broker and decouples collection from Redis. It is nonblocking on the request path. Overflow, retry exhaustion and abrupt exit can lose events; the metrics and docs expose that trade-off. A durable queue is on the roadmap if requirements justify it. Event IDs deduplicate batch replay; no global exactly-once or unique-person claim is made.

## Queries before rollups/partitions

The first daily series reads indexed raw events, explicitly in UTC. Monthly partitioning and persistent daily rollups belong to the larger scope and need migration/backfill/late-event rules. Adding them prematurely would increase operational surface without proving a useful behavior in this test.

## Cookie JWT and CSRF

The approved slice uses a 15-minute JWT cookie. Direct use of Spring's standard bearer authentication filter preserves CSRF protection; cookie authentication must not inherit the header-token exemption of the convenience resource-server DSL. Because JWT authentication is repeated on every request, automatic session CSRF rotation is suppressed; the explicit login/logout endpoints rotate it instead. The browser navigates to a freshly rendered page after each transition, and the smoke client follows the same contract. An isolated integration test uses actual rendered tokens and cookies across multiple reads and mutations. There is no refresh token or token revocation list. Logout expires the browser cookie; existing tokens retain their original expiration.

## Public patterns, synthetic business rules

The project demonstrates architecture, failure handling and tests with generic marketing data. It does not transcribe private implementations or distinctive commercial rules. The full roadmap remains available, but each future feature must meet this same exposure boundary.
