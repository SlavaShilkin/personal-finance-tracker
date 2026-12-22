# Architecture — baseline v1.1

This is the target design; implementation is incremental. Minor implementation choices may change through ADRs.

## System context and component boundaries

```mermaid
flowchart LR
    Browser[React browser] --> API[Finance API]
    Browser --> Identity[OIDC identity provider]
    API --> Identity
    API --> DB[(PostgreSQL)]
    API --> Storage[Private S3-compatible storage]
    DB --> Outbox[Outbox relay]
    Outbox --> Queue[SQS queues]
    Queue --> Worker[Finance Worker]
    Queue --> DLQ[Dead-letter queues]
    Worker --> DB
    Worker --> Storage
    Worker --> Notify[Notification adapter]
    Scheduler[Scheduler] --> Queue
```

Java-first modular application with two executable entry points. The API handles synchronous commands/queries and job orchestration. Worker processes import/report/notification jobs. One PostgreSQL database is intentional: shared financial invariants and atomic writes are more valuable than independent service databases in this project. This is not a set of independently owned microservices.

## Repository layout (target)

```text
personal-finance-tracker/
├── AGENTS.md
├── README.md
├── backend/
│   ├── pom.xml
│   ├── finance-core/          # financial use cases, domain and persistence adapters
│   ├── finance-api/           # Spring Boot HTTP entry point, Flyway migrations
│   ├── finance-worker/        # Spring Boot queue entry point
│   └── finance-common/        # only shared technical contracts, if justified
├── frontend/
│   ├── src/app/
│   ├── src/features/
│   └── src/components/
├── infrastructure/
│   ├── docker/
│   └── terraform/
│       ├── modules/
│       └── environments/dev/
├── docs/
│   ├── PROJECT_SPECIFICATION.md
│   ├── ROADMAP.md
│   ├── TASKS.md
│   ├── ARCHITECTURE.md
│   └── adr/
├── scripts/
└── .github/workflows/
```

Proposed Maven modules: core (library), API and worker depend on core; common only when a clear need arises. Core contains shared finance use cases so imported operations cannot bypass the same ledger rules as HTTP requests. Create modules only as needed. Java packages by feature (account, transaction, category, budget, analytics, identity, imports, reports, notification), with domain/application/infrastructure/api subdivisions where useful. Avoid cyclic dependencies and generic catch-all utility packages. Keep AWS SDK calls behind storage/messaging ports. Use one configurable S3/SQS adapter for local and AWS wherever practical; endpoint, credentials and path-style options differ by profile.

## Local and AWS deployment

| Capability | Local | AWS target |
| --- | --- | --- |
| UI | Vite dev server | Private S3 origin + CloudFront |
| HTTP | Spring Boot from IDE or Docker | ALB + ECS Fargate API |
| Background | Spring Boot worker | ECS Fargate worker, no public listener |
| Database | PostgreSQL Docker | Private RDS PostgreSQL |
| Identity | Keycloak 26.8.3 in an optional Compose profile (ADR-002) | Cognito user pool |
| Messaging | LocalStack SQS or supported alternative | SQS Standard + DLQ per work type |
| Files | LocalStack S3 or supported alternative | Private S3 buckets/prefixes |
| Scheduler | Local scheduled adapter | EventBridge Scheduler |
| Notifications | Local capture or in-app | SNS for operational events, verified email adapter for user email |
| Monitoring | Structured logs, Actuator | CloudWatch logs, metrics, alarms |
| Secrets | Untracked local config | Secrets Manager and task roles |
| Infrastructure | Compose | Terraform |

Local emulators are not guaranteed to match every AWS behavior; verify supported features/licensing when implementing and run cloud smoke tests later. No cloud dependencies for the initial local build.

```mermaid
flowchart TB
    User[Browser] --> CF[CloudFront]
    CF --> UI[Private S3 frontend origin]
    CF --> ALB[ALB / API origin]
    User --> Cognito[Cognito]
    subgraph VPC
       ALB --> ECS[ECS API tasks]
       Worker[ECS worker tasks]
       ECS --> RDS[(Private RDS)]
       Worker --> RDS
    end
    ECS --> Queue[SQS]
    Queue --> Worker
    ECS --> S3[Private S3 artifacts]
    Worker --> S3
    Scheduler[EventBridge Scheduler] --> Queue
    Worker --> Notify[Notification service]
    ECS --> CW[CloudWatch]
    Worker --> CW
    ECR[ECR] --> ECS
    ECR --> Worker
```

Cloud design target: public-facing TLS entry point, private database, constrained security groups, no inbound access to worker. Decide private-task egress (NAT versus endpoints) after pricing and connectivity review; any cheaper development topology requires explicit documentation. Use separate ECS task execution and application task roles. GitHub Actions uses OIDC federation for AWS access, not long-lived keys. Configure encryption, backups, log retention, bucket lifecycle and budget alerts before deployment. CloudFront origin access policy keeps frontend bucket private; disable public access to financial artifacts. Direct signed uploads require restrictive CORS and object verification.

## Data model

UUID keys, owned records carry user_id, timestamps use Instant/UTC, transaction_date uses LocalDate. The core schema uses composite ownership foreign keys and scoped indexes to enforce domain access. Flyway evolves schemas alongside features; no initial speculative migration for every future table.

The DB-01 core ER model is below. The diagram shows the core financial tables only; later features add their own tables. Composite keys are specified below the diagram because column-level `UK` marks would incorrectly imply that each column is unique by itself. See [ADR-003](adr/ADR-003-immutable-signed-entry-ledger.md) for entry signs, reversal rules, ownership, and which invariants need application-level checks.

```mermaid
erDiagram
    users ||--o{ accounts : owns
    users ||--o{ categories : owns
    users ||--o{ transactions : owns
    transactions ||--o{ ledger_entries : posts
    accounts ||--o{ ledger_entries : records
    categories o|--o{ transactions : classifies
    transactions ||--o| transfer_details : has
    transactions o|--o| transactions : reverses

    users {
        uuid id PK
        string issuer
        string subject
        string email
        string base_currency
        string timezone
    }
    accounts {
        uuid id PK
        uuid user_id FK
        string name
        string type
        string currency
        boolean active
        long version
    }
    categories {
        uuid id PK
        uuid user_id FK
        string name
        string type
        boolean active
    }
    transactions {
        uuid id PK
        uuid user_id FK
        string type
        string status
        uuid category_id FK
        date transaction_date
        uuid reverses_id FK,UK
        string description
    }
    ledger_entries {
        uuid id PK
        uuid user_id FK
        uuid transaction_id FK
        uuid account_id FK
        decimal signed_amount
        string currency
    }
    transfer_details {
        uuid transaction_id PK,FK
        decimal source_amount
        decimal destination_amount
        decimal exchange_rate
    }
```

Core ownership keys: `accounts`, `categories`, and `transactions` each have `UNIQUE (user_id, id)`; `accounts` also has `UNIQUE (user_id, id, currency)`. Entries and transaction category/reversal references use matching `(user_id, ...)` foreign keys. `users` has `UNIQUE (issuer, subject)`. Category name uniqueness is per user and type, case-insensitive. `transactions.reverses_id` is unique where non-null. Entry and operation-specific indexes are selected in DB-02 and measured when read paths exist.

| Table | Important fields / constraints |
| --- | --- |
| users | id, email, base_currency, timezone, issuer, subject, unique(issuer, subject) |
| accounts | id, user_id, name, type, currency, active, version |
| categories | id, user_id, name, type, active; normalized name uniqueness |
| transactions | id, user_id, type, status, category_id nullable, transaction_date, description, reverses_id unique where present |
| ledger_entries | id, transaction_id, account_id, user_id, signed_amount NUMERIC, currency; append-only |
| transfer_details | transaction_id, source/destination amount, FX rate where applicable |
| budgets | id, user_id, category_id, period_start, currency, limit_amount, version; unique logical period |
| exchange_rates | user_id, base, quote, effective_date, source, rate; positive |
| imports | id, user_id, account_id, object_key, status, mapping, counters |
| import_rows | import_id, row_number, status, external_id/fingerprint, transaction_id; unique(import_id, row_number) |
| reports | id, user_id, type, period, status, object_key |
| notifications | id, user_id, event_id/dedup_key, type, read_at, delivery status |
| idempotency_keys | user_id, operation, key, request_hash, result reference; scoped unique |
| outbox_events | event_id, aggregate_id, event_type, payload, status, attempts, next_attempt_at |
| processed_messages | consumer, event_id, completion metadata; scoped unique |

Ledger semantics: signed entries in tracked accounts, not a full general accounting double-entry system with external counterparty accounts. Income and expense use one signed entry; transfers use two, equal and opposite in the same currency. Cross-currency transfers store both original amounts; no cross-currency sum invariant. Opening and correction entries are separate operation types. A posted balance includes original and reversal entries. Use constraints plus transaction-level validation and tests. Introduce cached balances only after measurement, with reconciliation against ledger.

Money model (DB-03): `finance-core` uses `BigDecimal` for signed money and positive exchange rates. EUR, USD and UAH amounts have at most 17 integral and 2 fractional digits; rates have at most 12 integral and 12 fractional digits. Plain decimal strings with excess input scale, including trailing zeros, are rejected. Domain money values normalize to two fractional digits. Multiplication by a rate is exact until the result is rounded once to the target currency's two digits using `HALF_EVEN`. Reverse rates are calculated to 12 digits with `HALF_EVEN`; a result outside the supported rate range is rejected. Conversion is for valuation or a suggested amount; a cross-currency transfer retains its actual booked source and destination amounts. PostgreSQL uses unconstrained `NUMERIC` plus V3 `CHECK` constraints so inserts with excess scale fail instead of being silently rounded by a column type.

## API baseline

JSON REST API under /api/v1. Use 201 for synchronous creation, 202 for accepted background work, 400 for malformed/invalid inputs, 401 unauthenticated, 404 for absent/non-owned private resources, 409 for conflicting state/idempotency. AUTH-02 validates bearer access-token signature, expiry, issuer and `finance-api` audience through Spring Security's resource server; the health endpoint remains public. AUTH-03 maps validated issuer and subject to the local application user. No custom JWT/password issuing logic in business code. Local OIDC provider implements interactive login, registration and session management. Cloud uses Cognito authorization-code flow with PKCE; migration of existing local identities is not assumed.

AUTH-03 provisions the application user on the first authenticated `GET /users/me` or `PATCH /users/me`. The unique `(issuer, subject)` constraint and an insert-on-conflict transaction keep the application UUID stable across concurrent requests. `CurrentUser` is the shared boundary that reads the authenticated JWT and resolves the local application UUID for private controllers; controllers do not parse issuer or subject. Email is optional profile data copied from the first token when present; it is never an identity key. Initial settings are EUR and UTC. UTC is a temporary default until the user chooses a timezone in profile settings. `PATCH /users/me` can change base currency and timezone independently; the API takes the identity only from the validated JWT. The profile contract is in [openapi-auth-03.yaml](openapi-auth-03.yaml).

| Resource | Endpoints (planned) |
| --- | --- |
| Profile | GET /users/me; PATCH /users/me |
| Accounts | GET/POST /accounts; GET/PATCH /accounts/{id}; POST /accounts/{id}/archive; GET /accounts/{id}/balance |
| Categories | GET/POST /categories; PATCH /categories/{id}; POST /categories/{id}/archive |
| Transactions | GET/POST /transactions; GET /transactions/{id}; POST /transactions/transfers; POST /transactions/{id}/reverse; draft update when enabled |
| Budgets | GET/POST /budgets; PATCH /budgets/{id}; GET /budgets/{id}/progress |
| FX | GET/POST /exchange-rates |
| Analytics | GET /analytics/summary; /analytics/categories; /analytics/trends |
| Imports | POST /imports (upload URL); POST /imports/{id}/uploaded; PUT /imports/{id}/mapping; GET /imports/{id}/preview; POST /imports/{id}/confirm; GET /imports/{id}; GET /imports/{id}/errors |
| Reports | GET/POST /reports; GET /reports/{id}; GET /reports/{id}/download; GET/PUT /report-schedule |
| Notifications | GET /notifications; POST /notifications/{id}/read |

Example request:

```json
{
  "accountId": "account-uuid",
  "categoryId": "category-uuid",
  "type": "EXPENSE",
  "amount": "45.50",
  "currency": "EUR",
  "transactionDate": "2026-12-20",
  "description": "Groceries"
}
```

POST /transactions uses Authorization: Bearer token and Idempotency-Key. Return an ID, status and canonical decimal string. OpenAPI defines exact schemas before each frontend slice.

## Async reliability

```mermaid
sequenceDiagram
    participant A as API
    participant D as PostgreSQL
    participant R as Outbox relay
    participant Q as SQS
    participant W as Worker
    A->>D: Commit job + outbox event atomically
    A-->>A: Return 202 + job ID
    R->>D: Claim pending event
    R->>Q: Send event (event ID, job ID)
    R->>D: Mark sent after success
    Q->>W: Receive event (may repeat)
    W->>D: Commit idempotent work and progress
    W->>Q: Delete message after durable success
```

Lease outbox rows with recoverable claims (e.g. SKIP LOCKED with lease expiry). A crash after sending but before recording success can duplicate messages. Consumer deduplicates by event/job and persists progress in the same DB transaction as effects; import additionally uses per-row uniqueness. Use bounded retry and backoff, visibility timeout/extension appropriate to work duration, DLQ for exhausted attempts, and a documented safe redrive. Never acknowledge before durable completion. Scheduled jobs have deterministic period keys. Handle graceful worker shutdown without acknowledging unfinished jobs.

## Testing and review

Unit tests for money, states and mapping; the local Docker Compose PostgreSQL database for constraints, rollback, migrations, competing idempotency and ownership; supported AWS emulator plus real AWS smoke tests for S3/SQS; browser E2E for user journeys. Integration tests use temporary schemas and clean up their own objects so the development database remains usable. Use a single migration owner in deployed environments; worker should validate, not race API migrations. Health/readiness endpoints reveal no secrets. Test failure injection for publish outage, duplicate delivery, interrupted import and DLQ recovery.

## ADRs to write at implementation time

- ADR-001: Modular application, shared finance core and two executable entry points.
- ADR-002: Local OIDC identity and Cognito portability.
- ADR-003: Immutable signed-entry ledger and reversal semantics.
- ADR-004: PostgreSQL outbox and SQS processing semantics.
- ADR-005: Cloud networking, cost controls and deployment topology.
