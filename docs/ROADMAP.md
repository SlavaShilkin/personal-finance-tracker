# Development Roadmap — v1.1

All twelve stages are retained. The stages are delivery gates, not fixed-week deadlines. Finish a small, testable slice at a time; estimate effort only after breaking down its tasks. The current stage is 3; Stages 1 and 2 were accepted.

## Stage 1 — Project Foundation
**Goal:** reproducible local backend development.
- Commit the agreed documentation; add Maven parent and Java 25 toolchain, Spring Boot API and minimal core module.
- Add PostgreSQL Compose service with health check and environment configuration; Flyway first migration; minimal health endpoint.
- Configure CI for compile/test, basic formatting and README launch instructions. Introduce worker only as needed (minimal scaffold is acceptable).
**Learn:** Maven module boundaries, container networking, configuration, migration and build reproducibility.
**Exit gate:** clean checkout builds and tests; Compose starts PostgreSQL, migration succeeds, health endpoint responds; CI passes.
**Tasks:** PF-01–PF-08.

## Stage 2 — Database Design
**Goal:** implement the financial data foundation.
- Design user/account/category/transaction/ledger schemas, ownership constraints, indexes and migration strategy.
- Add immutable money model, explicit precision/scale and test fixtures that verify ledger balance sums. Implement the production balance query in ACC-03.
- Document schema diagram and ledger invariants before implementation; add later tables when needed.
**Learn:** PostgreSQL ACID, indexes, constraints and query plans.
**Exit gate:** integration tests prove ownership constraints, exact decimal storage and schema evolution from clean DB.
**Tasks:** DB-01–DB-04.

## Stage 3 — Authentication and Security (current)
**Goal:** protect private APIs without coupling business logic to identity provider.
- Decide local OIDC provider (proposed Keycloak) and define issuer/subject mapping, session flows, JWT validation and authorization.
- Add profile/settings, user provisioning, negative tests and secure configuration.
- Begin React application only after stable authentication contract: sign-in, callback and profile shell.
**Learn:** OAuth/OIDC, Spring Security resource server, identity federation/Cognito concepts.
**Exit gate:** two-user integration tests deny cross-user access and invalid tokens; local sign-in works.
**Tasks:** AUTH-01–AUTH-05, FE-01.

## Stage 4 — Core Finance
**Goal:** complete manual finance workflows.
- Implement account, category, income/expense, drafts, transfers, reversals, balance and paginated history.
- Protect writes with idempotency, ensure atomic transfers, verify concurrency and same-/cross-currency rules.
- Add React accounts, categories and transaction screens after backend tests.
**Learn:** domain boundaries, transactions, locks, idempotency, query testing.
**Exit gate:** manual journey and repeat/rollback/concurrency tests pass; financial amounts reconcile.
**Tasks:** ACC-01–ACC-03, CAT-01–CAT-02, TRX-01–TRX-06, FE-02.

## Stage 5 — Budgets and Analytics
**Goal:** make financial records useful.
- Add monthly budgets, period queries, category breakdown, historical FX and 12-month trends.
- Add dashboard, budgets and analytics React slices.
**Learn:** SQL aggregation, index tuning, calendar boundaries and FX precision.
**Exit gate:** known fixtures match dashboard/budget values; missing rates handled explicitly; transfers not counted as spending.
**Tasks:** ANA-01–ANA-03, BUD-01–BUD-02, FE-03.

## Stage 6 — Asynchronous Processing
**Goal:** reliable Java background work locally.
- Configure supported SQS emulator and worker, message contracts, polling, visibility, retry and DLQ.
- Build transactional outbox and consumer deduplication; add failure injection and job status.
**Learn:** SQS delivery semantics, long polling, outbox, graceful shutdown.
**Exit gate:** simulate publish outage and duplicate delivery; committed work is recoverable and not duplicated; DLQ and redrive are documented.
**Tasks:** ASY-01–ASY-05.

## Stage 7 — CSV Import and S3
**Goal:** import real-format synthetic statements safely.
- Implement private storage, presigned upload, mapping/preview, parser, validation, deduplication and confirmed async import.
- Expose progress/errors and build import React slice.
**Learn:** S3 object keys, signed URLs, IAM concepts, streaming and batching.
**Exit gate:** fixture with valid/invalid/duplicate rows processes correctly; restart/replay produces no duplicate accepted rows; unauthorized download denied.
**Tasks:** IMP-01–IMP-07, FE-04.

## Stage 8 — Reports and Notifications
**Goal:** complete background business features.
- Develop report generation, private downloads, monthly scheduling and in-app/email notifications.
- Test deterministic period keys and budget threshold deduplication; add reports/notification screens.
**Learn:** EventBridge Scheduler concepts, SNS, notification delivery trade-offs, retention.
**Exit gate:** scheduled and on-demand artifacts reconcile with analytics; notification replay is safe.
**Tasks:** REP-01–REP-03, NOT-01–NOT-03, FE-05.

## Stage 9 — Frontend Completion
**Goal:** integrate the React slices added in Stages 3–8 into a coherent product.
- Complete navigation, responsive layouts, accessibility, validation, error/loading states and API integration.
- Add browser E2E tests for core journeys and local full-stack launch.
**Learn:** API contract evolution, browser authentication, E2E testing.
**Exit gate:** clean checkout enables full local demo; acceptance journeys pass in browser.
**Tasks:** FE-06–FE-08.

## Stage 10 — AWS Infrastructure
**Goal:** deploy locally proven functionality to a controlled AWS dev account.
- Establish billing alerts, MFA, CLI and least-privilege IAM; choose region and network design after estimating cost.
- Learn core services in small manual or Terraform-backed labs; deploy ECR images, ECS API/worker, ALB, RDS, private S3, SQS/DLQ, Cognito, Secrets Manager and CloudFront.
- Configure scheduler, notification channel and CloudWatch. Validate each service and clean up unneeded resources. Optionally compare a small Lambda adapter with Java worker runtime.
**Learn:** ECS task roles, VPC/security groups, managed database, IAM, cloud networking and hosting.
**Exit gate:** smoke-test complete deployed journey over TLS; no public database or financial artifacts; cost and teardown documented.
**Tasks:** AWS-01–AWS-09.

## Stage 11 — Terraform and CI/CD
**Goal:** reproducible and controlled deployments.
- Codify cloud topology during Stage 10 experiments and complete reusable modules now. Use secured remote state, locking, environment inputs and plan review.
- Use GitHub Actions build/test plus ECR publish and deployment via OIDC and protected environment; separate migration and application rollout steps.
- Define rollback and destroy instructions.
**Learn:** IaC lifecycle, dependency graph, state, federated CI credentials.
**Exit gate:** demonstrate reviewed plan, repeatable apply, successful release and rollback; no persistent CI keys.
**Tasks:** DEV-01–DEV-04.

## Stage 12 — Production Readiness and Portfolio
**Goal:** demonstrate operational engineering and explain the design.
- Review security, privacy, access, cost, backups/restore, alarms, log retention and worker scaling.
- Run end-to-end/failure tests, capture measured demo performance and document known limits.
- Create architecture diagram, ADRs, demo script and accurate CV summary covering only implemented features.
**Learn:** CloudWatch alarms, scaling, incident response, data recovery and cloud trade-offs.
**Exit gate:** restore drill, queue recovery, E2E demo and operational checklist pass; deployment and teardown instructions verified.
**Tasks:** OPS-01–OPS-05.

## Definition of Done

A task is done only when its acceptance criteria are met, relevant tests pass, security/ownership and financial invariants are preserved, docs and API contracts are updated, and changes have been reviewed. Capture the PR/commit and verification evidence in the backlog. Do not mark planned features complete. AWS rollout requires explicit cost approval and verification on real AWS; emulation alone is insufficient.
