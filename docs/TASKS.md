# Project Backlog — v1.1

Status legend: TODO, IN PROGRESS, REVIEW, DONE, BLOCKED. P0 = core/foundation, P1 = full-product capabilities, P2 = later cloud/operational work (not dropped from scope). IDs are stable; split large tasks by adding suffixes if needed.

**Current:** DB-01 through DB-04 are DONE and owner accepted. AUTH-01 — local OIDC provider and ADR (DONE, owner accepted). AUTH-02 — resource-server authentication (DONE, owner accepted). AUTH-03 — profile and identity mapping (DONE, owner accepted). AUTH-03 review evidence: `./mvnw --batch-mode clean install` passed 7 core and 19 API tests, including five PostgreSQL profile tests for stable IDs, concurrent provisioning, user isolation, validation, and authentication; `git diff --check` passed. AUTH-02 review evidence: `./mvnw clean install` passed 7 core and 14 API tests, including eight signed-JWT filter-chain checks for valid, absent, malformed, wrongly signed, wrong-issuer, wrong-audience, and expired tokens; a live Keycloak access token reached API routing (404 for a nonexistent private path versus 401 without a token); public health returned 200. `docker compose --profile auth config --quiet` and `git diff --check` passed. AUTH-01 review evidence: the Keycloak 26.8.3 realm imported, discovery returned the expected issuer, and a synthetic-user HTTP smoke test passed registration, authorization code with PKCE, `finance-api` audience, refresh, RP-initiated logout, rejected refresh after logout, repeat login, and rejected password grant. Compose configuration and `git diff --check` passed. DB-04 review evidence: `./mvnw clean install` passed 7 unit and 6 PostgreSQL integration tests, including transfer rollback and exact signed-entry sums; `git diff --check` passed. PF-08 — Local run docs (DONE, owner accepted). PF-07 was accepted by the owner: PR #1 passed the `backend` check and was merged; an active ruleset requires that check on the default branch. For PF-08, the local Compose service became healthy, the Maven Wrapper build passed one PostgreSQL integration test, the API reported Flyway V1 up to date, and `/actuator/health` returned `UP`. A separate archive of tracked Git files with synthetic `.env` also passed `./mvnw clean install` against a fresh Compose volume. The API, Compose services, and temporary test volume were removed after verification.

## 1. Foundation

| ID | Status | Priority | Task | Acceptance criteria |
| --- | --- | --- | --- | --- |
| PF-01 | DONE | P0 | Repository | Repository created and cloned (owner confirmed). |
| PF-02 | DONE | P0 | Project docs | Six English docs reviewed, committed and cross-linked. |
| PF-03 | DONE | P0 | Maven parent/modules | JDK 25, parent POM and minimal API/core build with Maven wrapper; worker scaffold optional until ASY-01. |
| PF-04 | DONE | P0 | Spring Boot API | Local app starts; health endpoint responds; context test passes. |
| PF-05 | DONE | P0 | PostgreSQL Compose | DB healthy, persistent volume and untracked credentials; documented reset. |
| PF-06 | DONE | P0 | Flyway | Initial migration applies on clean DB; rerun succeeds without changes. |
| PF-07 | DONE | P0 | CI and quality | PR workflow builds/tests Java; no secrets or cloud provisioning. |
| PF-08 | DONE | P0 | Local run docs | Clean checkout steps verified, versions pinned and prerequisites recorded. |

## 2. Database

| ID | Status | Priority | Task | Acceptance criteria |
| --- | --- | --- | --- | --- |
| DB-01 | DONE | P0 | ER model and ledger ADR | Diagram and signed-entry invariants approved, ownership defined. |
| DB-02 | DONE | P0 | Core migrations | Users, accounts, categories, transactions and entries with keys, indexes and constraints. |
| DB-03 | DONE | P0 | Money model | Exact BigDecimal/NUMERIC behavior, supported scale and rounding unit-tested. |
| DB-04 | DONE | P0 | DB integration suite | Container tests cover schema, precision, invalid references, rollback. |

## 3. Identity / security

| ID | Status | Priority | Task | Acceptance criteria |
| --- | --- | --- | --- | --- |
| AUTH-01 | DONE | P0 | Local OIDC provider and ADR | Reproducible local realm/client, registration/login/logout flows; no committed credentials. |
| AUTH-02 | DONE | P0 | Resource-server authentication | Valid JWT succeeds; wrong issuer/audience/expiry fails. |
| AUTH-03 | DONE | P0 | Profile and identity mapping | Unique issuer+subject mapping; base currency/timezone settings. |
| AUTH-04 | TODO | P0 | Ownership enforcement | Owned resource access consistently scoped; non-owned IDs return 404. |
| AUTH-05 | TODO | P0 | Security tests | Two-user isolation and invalid token cases; refresh/logout behavior tested through provider. |

## 4. Core finance

| ID | Status | Priority | Task | Acceptance criteria |
| --- | --- | --- | --- | --- |
| ACC-01 | TODO | P0 | Create/list/rename accounts | Only owned accounts returned; EUR/USD/UAH and account type validated. |
| ACC-02 | TODO | P0 | Archive and opening balance | Historical records retained; opening operation not counted as income. |
| ACC-03 | TODO | P0 | Ledger balance | Exact signed-entry sum incl. reversal; no mutable balance authority. |
| CAT-01 | TODO | P0 | Default/custom categories | Per-user seeded and custom categories, type and normalized uniqueness enforced. |
| CAT-02 | TODO | P0 | Category lifecycle | Rename/archive retains history; archived categories not available for new operations. |
| TRX-01 | TODO | P0 | Income/expense and drafts | Posted entries exact and immutable; drafts editable without balance effects. |
| TRX-02 | TODO | P0 | Transfers | Same-/cross-currency owned-account operations atomic; rollback tests. |
| TRX-03 | TODO | P0 | Reversal | Exact inverse entries; cannot reverse the same operation twice. |
| TRX-04 | TODO | P0 | History API | Stable pagination and supported filters; ownership checks. |
| TRX-05 | TODO | P0 | Idempotency | Same request/key returns one result; conflict on changed payload; concurrent tests. |
| TRX-06 | TODO | P0 | Finance integration suite | Transfer/reversal concurrency, currency validation and ledger reconciliation. |

## 5. Analytics and budgets

| ID | Status | Priority | Task | Acceptance criteria |
| --- | --- | --- | --- | --- |
| ANA-01 | TODO | P1 | Historical FX | Positive dated rates and conversion/missing-rate rules tested. |
| ANA-02 | TODO | P1 | Dashboard summary | Income/expense/net balances match fixtures; transfers/openings excluded from flow. |
| ANA-03 | TODO | P1 | Category and trend queries | Month boundaries and 12-month trends correct; explain query plans. |
| BUD-01 | TODO | P1 | Monthly budget CRUD | Valid limit and unique category/month; copy/update future budget. |
| BUD-02 | TODO | P1 | Progress and history | Net expense utilization, remainder and historical periods exact. |

## 6. Messaging

| ID | Status | Priority | Task | Acceptance criteria |
| --- | --- | --- | --- | --- |
| ASY-01 | TODO | P1 | Local SQS + worker | Supported local emulator; worker starts and processes test message. |
| ASY-02 | TODO | P1 | Messaging port/contracts | Versioned event envelope with stable IDs; local/cloud profiles. |
| ASY-03 | TODO | P1 | Transactional outbox | Job and event committed atomically, interrupted publish recoverable. |
| ASY-04 | TODO | P1 | Consumer retries/DLQ | Ack only after durable effects; repeated events deduplicated; bounded retries. |
| ASY-05 | TODO | P1 | Reliability tests | Duplicate delivery, visibility expiry, failed publish, restart and safe redrive tested. |

## 7. CSV import

| ID | Status | Priority | Task | Acceptance criteria |
| --- | --- | --- | --- | --- |
| IMP-01 | TODO | P1 | S3 storage port | Private storage, scoped presigned upload, object verification, size limit. |
| IMP-02 | TODO | P1 | Parser and mapping | Document generic CSV and supported formats; bounded parse, explicit column mapping. |
| IMP-03 | TODO | P1 | Preview and validation | Valid/invalid/suspected duplicate rows shown; confirmation required. |
| IMP-04 | TODO | P1 | Deduplication | Stable external IDs unique; ambiguous fingerprints flagged for review. |
| IMP-05 | TODO | P1 | Confirm async import | Job and outbox atomic; row-level idempotency and same finance invariants. |
| IMP-06 | TODO | P1 | Job progress/error report | Accurate counts, owned status and error download; CSV formula safety. |
| IMP-07 | TODO | P1 | Import failure tests | Partial success, replay, invalid file, size limit and cross-user access tested. |

## 8. Reports and notifications

| ID | Status | Priority | Task | Acceptance criteria |
| --- | --- | --- | --- | --- |
| REP-01 | TODO | P1 | Report jobs and CSV | Owned on-demand reports match API values; CSV formula safety. |
| REP-02 | TODO | P1 | PDF and download | Readable PDF, private storage, authorized short-lived download. |
| REP-03 | TODO | P1 | Monthly scheduling | Local scheduling adapter; deterministic period key prevents duplicates. |
| NOT-01 | TODO | P1 | In-app notifications | Import/report completion events visible once; read tracking. |
| NOT-02 | TODO | P1 | Budget thresholds | 80% and 100% threshold deduplication per revision/period. |
| NOT-03 | TODO | P1 | Opt-in email adapter | Local capture, retry/error tests, no sensitive financial payload. |

## 9. Frontend (incremental milestones)

| ID | Status | Priority | Task | Acceptance criteria |
| --- | --- | --- | --- | --- |
| FE-01 | TODO | P1 | React foundation/auth (Stage 3) | Vite/TS shell, routes, sign-in callback and profile; API auth tested. |
| FE-02 | TODO | P1 | Core pages (Stage 4) | Accounts, categories, transactions/transfers/reversals work end to end. |
| FE-03 | TODO | P1 | Dashboard and budgets (Stage 5) | Exact displayed totals, charts and filters match API. |
| FE-04 | TODO | P1 | Import UI (Stage 7) | Upload, mapping, preview, confirm, progress and errors visible. |
| FE-05 | TODO | P1 | Reports/notifications UI (Stage 8) | Report generation/download and in-app alerts accessible. |
| FE-06 | TODO | P1 | UI quality | Responsive views, labels, keyboard navigation, error/empty/loading states. |
| FE-07 | TODO | P1 | React E2E suite | Playwright full user journey and cross-user denial; frontend unit tests in CI. |
| FE-08 | TODO | P1 | Full local launch | Complete application reproducibly runs with Compose/verified docs. |

## 10. AWS deployment

| ID | Status | Priority | Task | Acceptance criteria |
| --- | --- | --- | --- | --- |
| AWS-01 | TODO | P2 | Account safety / cost | MFA, CLI access, region and budget alerts reviewed before paid resources. |
| AWS-02 | TODO | P2 | VPC and IAM | Network/cost ADR, minimal IAM roles, private DB, documented egress. |
| AWS-03 | TODO | P2 | ECR and ECS | API and worker containers deploy; health checks and task roles work. |
| AWS-04 | TODO | P2 | ALB / TLS and RDS | TLS access, private RDS, Secrets Manager, migration and backups configured. |
| AWS-05 | TODO | P2 | S3 and SQS | Private buckets, queues/DLQs, production profile integration smoke-tested. |
| AWS-06 | TODO | P2 | Cognito | Cloud login/logout, verified email and password recovery; token and ownership tests. |
| AWS-07 | TODO | P2 | CloudFront / React | Private UI origin, API routing, deep links, HTTPS and auth callback work. |
| AWS-08 | TODO | P2 | Schedule / notifications | EventBridge and verified email path tested; SNS operational alerts configured. |
| AWS-09 | TODO | P2 | CloudWatch and smoke tests | Logs, alarms, end-to-end real AWS smoke tests and cleanup runbook. |

## 11. IaC and deployment

| ID | Status | Priority | Task | Acceptance criteria |
| --- | --- | --- | --- | --- |
| DEV-01 | TODO | P2 | Terraform state/modules | Versioned module layout, remote encrypted state/locking and environment config. |
| DEV-02 | TODO | P2 | Reproduce infrastructure | Reviewed plan, apply and documented destroy verified. |
| DEV-03 | TODO | P2 | GitHub Actions CD | OIDC access, build/test/publish/deploy with protected approvals. |
| DEV-04 | TODO | P2 | Release/rollback | Schema migration sequence and image rollback documented and exercised. |

## 12. Operational readiness

| ID | Status | Priority | Task | Acceptance criteria |
| --- | --- | --- | --- | --- |
| OPS-01 | TODO | P2 | Security/privacy review | IAM, ownership, encryption, retention, recovery and account/data deletion policy reviewed. |
| OPS-02 | TODO | P2 | Backup and recovery | RDS restore drill and SQS/DLQ recovery documented and tested. |
| OPS-03 | TODO | P2 | Metrics and scaling | Queue age, backlog, failure alarms; worker scaling and shutdown verified. |
| OPS-04 | TODO | P2 | Performance and E2E | Document hardware/dataset and measured latency/import throughput; final smoke test. |
| OPS-05 | TODO | P2 | Portfolio demo | Accurate README, ADRs, diagrams, demo script, known limitations and cost cleanup. |

## Issue template

- ID / title:
- Goal and linked requirement:
- In scope / out of scope:
- Prerequisites:
- Acceptance criteria:
- Test plan (positive, negative, failure cases):
- Implementation notes / ADR:
- PR / commit:
- Review result and verification evidence:

When a task is accepted, change its status and attach evidence. Do not infer completion from an AI-generated summary alone.
