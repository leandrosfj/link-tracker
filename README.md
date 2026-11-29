# Link Tracker

[![CI](https://github.com/leandrosfj/link-tracker/actions/workflows/ci.yml/badge.svg)](https://github.com/leandrosfj/link-tracker/actions/workflows/ci.yml)

Campaign links, short URLs and click activity, built with Java 21 and Spring Boot.

Marketing teams need consistent campaign tags and a redirect that keeps working when a cache is unavailable. This independent demonstration makes that behavior visible: create a link, follow it, inspect the clicks and stop Redis without breaking the redirect.

![Workspace with fictional campaign data](docs/screenshots/v0.1.0-workspace-desktop.png)

## Run locally

Install Docker with Compose, then run from the repository root:

```sh
docker compose up --build
```

Open [localhost:8080](http://localhost:8080). Local demo account:

- Email: `admin@example.com`
- Password: `DemoLink2026!`

No external account or API key is needed. Compose supplies unmistakably fictional local values. PostgreSQL data persists in a project-specific volume; Redis is disposable. Only the application binds a host port, on loopback. Copy `.env.example` to `.env` if you want to change local settings. Changing `DEMO_PASSWORD` after the account exists does not change its stored password; see [operations](docs/OPERATIONS.md).

## What this version demonstrates

- JWT cookie authentication, CSRF protection, request validation and local rate limits.
- Workspace-scoped SQL queries, versioned Flyway migrations and mutation audit.
- Exact destination host allowlists, random base62 codes, UTM composition and expiration.
- Redis cache-aside with a five-second TTL, bounded timeouts and PostgreSQL fallback.
- Asynchronous, bounded click collection with batch retries and event-ID deduplication.
- UTC daily series, a responsive administration interface and reproducible fictional fixtures.
- Real PostgreSQL/Redis integration tests, browser checks and CI configuration.

This is the first slice. Campaign CRUD, multiple-workspace administration, OPERATOR permissions, CSV operations and advanced analytics remain in the [full scope](docs/PROJECT_SCOPE.md) and [roadmap](docs/ROADMAP.md).

## Architecture

```mermaid
flowchart LR
    Browser[Browser: panel and API] --> App[Spring Boot application]
    Visitor[Visitor] --> Redirect[GET /code]
    Redirect --> Cache[(Redis: optional cache)]
    Redirect -->|miss or cache unavailable| DB[(PostgreSQL)]
    Redirect -->|302 no-store| Destination[Allowed HTTPS destination]
    Redirect -->|nonblocking offer| Queue[Bounded in-process queue]
    Queue --> Worker[Scheduled batch worker]
    Worker --> DB
    App --> DB
```

The redirect reads only link configuration. Click writes happen later. Redis is not the event transport: its failure does not disable collection. Database failure still limits availability when a valid cached link is unavailable.

## Decisions and limits

| Decision | Benefit | Cost |
|---|---|---|
| One application, Spring JDBC | Small deployment and explicit queries | No ORM mapping layer |
| Five-second cache TTL | Small, bounded stale window | Deactivation may take five seconds |
| In-process click queue | Few local dependencies; independent of Redis | Abrupt exit or overflow may lose clicks |
| UUID event IDs and database uniqueness | Replayed batches do not create extra rows | Counts are events, not unique people |
| JWT cookie, no refresh token | Short, simple local session | Re-login after 15 minutes; logout does not revoke copied tokens |
| One seeded workspace and ADMIN | A testable first delivery | No workspace/role management UI yet |

Read [decisions](docs/DECISIONS.md) for the full reasoning and [security](docs/SECURITY.md) for trust boundaries. There is no performance claim without a measured workload.

## Verify

Java 21 and Docker are needed for the Java checks; Maven is downloaded by the wrapper.

```sh
./mvnw verify
python3 scripts/smoke.py --redis-outage
```

The second command requires the Compose stack to be running and briefly stops only its Redis service, restoring it afterward. If you used a custom Compose project name, pass `--compose-project NAME`.

Optional real-browser checks and screenshot generation require Node.js 22+:

```sh
npm ci
npx playwright install chromium
npm run test:e2e
npm run screenshots
```

The local acceptance gate passed 38 Java tests, 6 desktop/mobile browser checks and the real Redis-off smoke exercise. See [testing](docs/TESTING.md) for boundaries and recorded evidence. [GitHub Actions](.github/workflows/ci.yml) runs the checks; a hosted CI result/badge will be added after the repository is actually published.

## Documentation and reusable images

- [Complete scope](docs/PROJECT_SCOPE.md) and [delivery roadmap](docs/ROADMAP.md)
- [Architecture and data model](docs/ARCHITECTURE.md)
- [API contracts and examples](docs/API.md)
- [Configuration, startup and failure operation](docs/OPERATIONS.md)
- [Security, privacy and exposure boundaries](docs/SECURITY.md)
- [Tests and verification evidence](docs/TESTING.md)
- [Technical decisions](docs/DECISIONS.md)
- [Screenshot catalog and reproduction](docs/screenshots/README.md)

All images are real captures of this demonstration with fictional data. They are stored as original PNGs, at desktop and mobile resolutions, for reuse in portfolio material. They do not show a production system or imply production traffic.

## License

[MIT](LICENSE). This independently authored demonstration intentionally illustrates common engineering patterns. It contains no private source code, partner contracts or proprietary business behavior.

<details>
<summary>Visão geral em português</summary>

O Link Tracker demonstra criação de links com UTM, encurtamento, autenticação, cache com fallback e análise de cliques. É uma reconstrução independente com dados fictícios.

Para testar: execute `docker compose up --build`, abra `http://localhost:8080` e entre com `admin@example.com` / `DemoLink2026!`. Os testes Java rodam com `./mvnw verify`; o roteiro `python3 scripts/smoke.py --redis-outage` verifica a aplicação e o redirecionamento com o Redis desligado.

Esta primeira versão tem um workspace de demonstração e uma conta ADMIN. A fila de cliques é local e pode perder eventos em quedas abruptas ou sobrecarga; desativação pode levar até cinco segundos. As funcionalidades restantes estão preservadas no escopo completo e no roadmap. A documentação inclui contratos, operação, decisões e testes; a galeria mantém prints desktop/mobile reais e reutilizáveis.

</details>
