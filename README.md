# Ledger Service

[![CI](https://github.com/anshgupta4756/ledger-service/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/anshgupta4756/ledger-service/actions/workflows/ci.yml)

An idempotent payment and double-entry ledger with a Spring Boot API, PostgreSQL persistence, RabbitMQ outbox delivery, and a React dashboard. Money is stored as integer paise; ledger entries are append-only.

## Architecture

```mermaid
flowchart LR
    Browser[React + Vite frontend] -->|JWT / REST| API[Spring MVC controllers]
    API --> Services[Ledger and auth services]
    Services -->|JPA + JDBC| DB[(PostgreSQL 16)]
    Flyway[Flyway migrations] --> DB
    Services -->|same transaction| Outbox[(Outbox events)]
    Outbox --> Publisher[Scheduled publisher<br/>FOR UPDATE SKIP LOCKED]
    Publisher --> MQ[(RabbitMQ)]
    MQ --> Consumer[Event consumer]
    Webhook[Signed payment webhook] --> API
```

## Schema

- `users`: normalized email and BCrypt password hash.
- `accounts`: customer or SYSTEM account, integer-paise balance, optimistic version, optional owner.
- `transactions`: immutable deposit or transfer records with source, destination, and amount.
- `ledger_entries`: immutable debit and credit entries for each transaction.
- `idempotency_keys`: request hash and stored response keyed by the caller's idempotency key.
- `webhook_events`: request hash and saved response keyed by payment event ID.
- `outbox_events`: transaction event payload and publication status.
- `processed_outbox_events`: outbox IDs already handled by the consumer.

Flyway migrations are in `src/main/resources/db/migration`. New schema changes belong in a new migration; do not edit an applied migration.

## Run locally

Requirements for the full containerized demo: Docker Compose. Java 25 and Node.js/npm are needed for source development.

1. Build and start the frontend, API, PostgreSQL, and RabbitMQ:

   ```powershell
   docker compose up --build -d
   ```

   Open the frontend at `http://localhost:5173`; the API listens on `http://localhost:8080`. PostgreSQL is exposed on `localhost:5433` and RabbitMQ uses ports `5672` and `15672`.

   If port 8080 is busy, set the API host port and matching frontend API URL before building:

   ```powershell
   $env:APP_PORT = "8081"
   $env:VITE_API_BASE_URL = "http://localhost:8081"
   docker compose up --build -d
   ```

   Compose includes development-only fallback secrets; replace them for any shared or production deployment.

2. For frontend hot reload, stop the Compose frontend and run Vite:

   ```powershell
   docker compose stop frontend
   cd frontend
   npm ci
   npm run dev
   ```

3. To run the API from source instead of its container:

   ```powershell
   docker compose stop app frontend
   docker compose up -d postgres rabbitmq
   $secretBytes = New-Object byte[] 32
   $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
   $rng.GetBytes($secretBytes)
   $rng.Dispose()
   $env:LEDGER_JWT_SECRET = [Convert]::ToBase64String($secretBytes)
   $env:LEDGER_WEBHOOK_SECRET = "replace-with-a-private-webhook-secret"
   .\mvnw.cmd spring-boot:run
   ```

   `LEDGER_JWT_SECRET` is required and must be a Base64-encoded key of at least 32 bytes. It has no production-safe default. Set `VITE_API_BASE_URL` if the frontend must use a non-default API port.

Compose is a full local demo deployment. For a free-tier public deployment, follow the setup below.

The OpenAPI JSON and Swagger UI are available at `/v3/api-docs` and `/swagger-ui/index.html` and require authentication like other non-public API routes.

The status-only health endpoints are public at `/actuator/health/liveness` and `/actuator/health/readiness`. Readiness includes the database and RabbitMQ checks; health details and other Actuator endpoints are not exposed.

## Free-tier public demo deployment

The app is split across providers because Vercel hosts the static Vite frontend, not this long-running Java API:

- **Frontend:** Vercel Hobby (personal, non-commercial use).
- **API:** Render free Docker web service, configured by [`render.yaml`](./render.yaml).
- **PostgreSQL:** Neon Free.
- **RabbitMQ:** CloudAMQP Little Lemur.

Free tiers have limits and are best for a portfolio demo, not production. [Render](https://render.com/docs/free) sleeps after 15 minutes without traffic and can take about a minute to wake; its free service has 512 MB RAM. [Neon Free](https://neon.com/faqs/free-plan-limits-and-quotas) includes 1 GB storage and 100 compute-hours per month, and compute scales to zero after inactivity. [CloudAMQP Little Lemur](https://www.cloudamqp.com/plans/) has a 1 million-message monthly quota and 20-connection limit. [Vercel Hobby](https://vercel.com/docs/plans/hobby) is intended for personal, non-commercial projects. Confirm current provider terms before relying on these allowances.

### One-time setup

1. Push this repository to GitHub. Connect it to Render and create a Blueprint from the repository. Select the `main` branch and set the service's environment values when prompted. Use `http://localhost:5173` for `CORS_ALLOWED_ORIGINS` temporarily; replace it after the Vercel deployment.
2. Create a Neon Postgres project. Set `SPRING_DATASOURCE_URL` to its JDBC URL (`jdbc:postgresql://.../...?...sslmode=require`), and provide its database username and password.
3. Create a CloudAMQP Little Lemur instance. Set `LEDGER_RABBITMQ_HOST` to its hostname (without scheme), and set its username and password. The Blueprint uses TLS port `5671`.
4. Generate a Base64-encoded JWT key of at least 32 random bytes for `LEDGER_JWT_SECRET`; set a separate unpredictable value for `LEDGER_WEBHOOK_SECRET`. Do not reuse the development defaults or commit either secret.
5. In Vercel, import the same GitHub repository, set the project root directory to `frontend`, and set the production branch to `main`. Add `VITE_API_BASE_URL` with the Render API URL (for example, `https://ledger-service-api.onrender.com`), then deploy.
6. Copy the Vercel production URL into Render's `CORS_ALLOWED_ORIGINS` (one exact origin, with no trailing slash). Trigger a Render redeploy if needed.

GitHub Actions runs tests and container builds on pushes and pull requests. Render's `checksPass` setting deploys the API only after GitHub checks pass; Vercel's Git integration deploys the frontend from the configured production branch. Preview deployments may need their own CORS configuration. Neither provider can deploy the local workspace: push the changes to GitHub and connect the provider accounts first.

### Seed a demo account

The repeatable seeder registers or signs in using credentials supplied in the environment, creates `Demo Checking` and `Demo Savings`, then records one deposit and one transfer using stable idempotency keys. Re-running it does not duplicate those accounts or transactions. It never writes credentials to a file or prints the password.

Run it against the API you own (local or deployed):

```powershell
$env:API_BASE_URL = "https://your-api.onrender.com"
$env:DEMO_EMAIL = Read-Host "Demo email"
$securePassword = Read-Host "Demo password" -AsSecureString
$credential = New-Object System.Net.NetworkCredential("", $securePassword)
$env:DEMO_PASSWORD = $credential.Password
node .\scripts\seed-demo.mjs
Remove-Item Env:\DEMO_PASSWORD
```

Only publish demo credentials for a dedicated demo user with synthetic data. The seeder is repeatable, not destructive: the ledger is append-only, so reset a disposable demo database from a clean provider snapshot/branch rather than deleting ledger rows.

## Design decisions

- Transfers lock both accounts pessimistically in ascending ID order to prevent deadlocks and overdraws.
- Idempotency uses a database unique constraint; the request hash and saved response are written in the same transaction as the money movement.
- Each deposit or transfer writes its outbox event in the same database transaction. A scheduled publisher claims batches with `FOR UPDATE SKIP LOCKED`, waits for a correlated RabbitMQ publisher confirm, and only then records publication. Delivery is at-least-once: messages carry the outbox ID and the consumer records processed IDs transactionally to ignore redeliveries.
- The concurrency demo uses a shared 32-worker pool, a bounded queue, and a single-run permit; requests above 500 tasks are rejected.
- Payment webhooks use HMAC-SHA256 signatures and event-ID idempotency.
- The SYSTEM account is the counterparty for deposits. Customer balances cannot become negative.
- JWT-authenticated users can only list and operate on their own accounts; password hashes use BCrypt.

## Tests

Testcontainers integration tests require Docker:

```powershell
.\mvnw.cmd clean test
```

The eight backend integration tests cover concurrent transfers against limited funds, concurrent idempotency retries, auth and account ownership, API validation, signed webhook replay/conflict behavior, confirmed/deduplicated outbox delivery, public readiness, and malformed outbox messages. Two focused unit tests verify a broker NACK or confirmation timeout does not mark an event published. For the frontend:

```powershell
cd frontend
npm test
npm run build
```

The repeatable demo seeder also has dependency-free Node tests:

```powershell
node --test .\scripts\seed-demo.test.mjs
```

GitHub Actions runs the backend integration suite, frontend tests/build/audit, and scans both final container images for fixable HIGH and CRITICAL vulnerabilities. Dependabot checks Maven, npm, Docker base images, and GitHub Actions weekly. Fix scan findings before treating the default branch as release-ready.

## Reproducible read-only load check

Install [k6](https://grafana.com/docs/k6/latest/set-up/install-k6/), seed a dedicated demo user, then run this against your own staging or demo API:

```powershell
$env:API_BASE_URL = "https://your-api.onrender.com"
$env:DEMO_EMAIL = "the-demo-email"
$env:DEMO_PASSWORD = "the-demo-password"
k6 run --summary-export=performance-summary.json .\scripts\performance\read-api.js
```

The default workload is five virtual users for 30 seconds and only reads the account list and one account's ledger. The k6 summary records latency percentiles and request failures; no benchmark result is claimed here because it must be measured on the deployed environment. Record the date, deployment region/plan, cold-start versus warmed run, VU count, duration, and summary output before quoting any numbers. Do not run this against production or an API you do not own.

## Screenshots

The local UI captures use synthetic preview data; they are not production account records.

![Login](docs/screenshots/login.png)
![Dashboard](docs/screenshots/dashboard.png)
![Ledger](docs/screenshots/ledger.png)
![Concurrency lab](docs/screenshots/concurrency.png)
![Outbox](docs/screenshots/outbox.png)
