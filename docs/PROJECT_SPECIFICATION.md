# Personal Finance Tracker — Project Specification

Version 1.1 | Status: agreed direction; detailed design baseline

## 1. Purpose and delivery strategy

Build a useful personal finance application while acquiring demonstrable Java backend and AWS engineering skills for Senior Java Developer / AWS Backend Engineer roles.

All planned product features remain in scope. Deliver them incrementally, developing and testing locally first. Prioritize the Java backend, then add React screens as their corresponding APIs become stable. Complete frontend integration in Stage 9. Use actual AWS services after the related local workflows work, and automate the final environment.

This is a personal record-keeping application, not a bank or a payment processor. Transfers record money movements; they do not initiate bank payments. No live bank connections, investment advice, payment card processing or multi-user shared accounts are required in v1.

## 2. Users and primary journeys

One registered-user role. Each user has independent accounts, categories, budgets, imports, reports and settings. The user can:
1. Sign in, set a base currency and create accounts.
2. Record income or expenses, categorize transactions and view balances.
3. Record an internal transfer and correct a mistaken posted operation by reversing it.
4. Define monthly budgets and explore financial trends.
5. Import a bank statement, review proposed rows, confirm and inspect the background result.
6. Generate or schedule reports and receive notifications.

### FR-01 — Identity and settings
- Register, sign in/out, refresh a session, view/update profile; use email verification and password recovery for a real public deployment.
- Keep a stable application user ID mapped to the external identity issuer and subject. Use local identity for development and Cognito for AWS.
- Require authentication for all private endpoints and enforce ownership at every data access boundary; never trust a client-supplied user ID.
- Initial settings: base currency (EUR default), timezone (chosen by user), display name and notification preferences.
- Acceptance: two users cannot read or modify each other's objects, even by guessing identifiers; expired/malformed tokens fail; sign-out terminates the refresh session according to the identity provider.

### FR-02 — Accounts
- Create, list, rename and archive cash, bank, savings and credit-card accounts.
- Each account has exactly one currency, immutable after its first ledger entry.
- An optional starting balance is recorded as an opening-balance operation, not income.
- Archived accounts retain history and cannot receive new normal transactions; historical reversals remain possible.
- Negative balances are allowed for accurate record-keeping (including credit cards); no overdraft enforcement in v1.
- Acceptance: balance equals the sum of posted signed entries; archives are excluded from new account selectors but remain available in history.

### FR-03 — Categories
- Seed common income and expense categories per user; allow custom categories, rename and archive.
- Names are unique per user and type (case-insensitive). Referenced categories cannot be hard-deleted.
- Transfer and opening-balance operations do not require income/expense categories.
- Acceptance: category type matches transaction type; a category from another user cannot be assigned.

### FR-04 — Transactions and ledger
- Record positive amounts for INCOME and EXPENSE, with account, category, local transaction date and optional description.
- Record TRANSFER between two different owned accounts. Same-currency transfers have equal debit and credit amounts. Cross-currency transfers store actual source and destination amounts and their exchange rate.
- Use an immutable financial ledger with signed entries per account; entry creation and transaction header persist atomically. An optional DRAFT has no ledger impact. POSTED entries cannot be edited or deleted; correction is reversal plus optional replacement.
- Reversals append exact opposite entries, link to the original, and can succeed at most once. Entries of both original and reversal count in balance calculations.
- Protect creation, transfer and reversal with idempotency keys; same key and payload return the original result, same key with changed payload returns conflict.
- Filter by date range, account, category and type; stable pagination/sorting.
- Acceptance: forced failure during transfer rolls back both entries, repeated requests create no duplicates, and reversing an operation restores the net balance.

### FR-05 — Money and FX
- Use Java BigDecimal and PostgreSQL NUMERIC; API amounts and rates are decimal strings, parsed without floating-point currency arithmetic in React.
- Initial currencies EUR, USD, UAH use two decimal places. Reject excessive input precision; explicitly define rounding for conversion (proposed HALF_EVEN). Rates must be positive and retain sufficient precision.
- Store historical exchange rates with base, quote, effective date and source. Manual entry first; optional external provider later.
- Never sum amounts from different currencies without conversion. Use the actual booked amounts for transfers; show conversion date/rate for analytics. Missing rates make totals incomplete and visibly flagged, not zero.
- Acceptance: scale, conversion and rounding tests include small amounts, reverse rates and missing rates.

### FR-06 — Monthly budgets
- Create monthly category spending limits in the user's base currency, with one active limit per category/month/currency.
- Show planned amount, net actual expenses, remaining amount and utilization percentage. Exclude transfers/opening balances; reversals offset expense in their effective period.
- View historical months and copy limits into a future month. No automatic rollover in v1.
- Trigger notifications when crossing 80% and 100% in a period, at most once per threshold and budget revision.
- Acceptance: expenses and reversals update progress correctly, and repeated events do not duplicate threshold notifications.

### FR-07 — Dashboard and analytics
- Show balances by currency, current-month income, expenses, net cash flow, category breakdown, budget progress and 12-month trends.
- Allow a period filter; provide base-currency totals using documented historical conversion rules.
- Monthly flows use transaction dates in the user's calendar; balance valuation uses the selected as-of date. Transfers and openings are excluded from income/expense statistics.
- Acceptance: known fixture produces exact expected balances, monthly aggregates and category totals without cross-user leakage.

### FR-08 — Bank statement CSV import
- Choose a target account and upload a bounded-size CSV to private object storage using a short-lived upload URL.
- Support a documented generic CSV format first, then reusable column mappings for bank exports. Map date, amount/sign, description, optional external ID and currency; validate account currency and parse formats explicitly.
- Show a preview, invalid rows and suspected duplicates before confirmation. Confirming creates an async job via transactional outbox and SQS.
- Worker processes rows in bounded batches through the same finance use cases as manual operations. Recheck duplicates at insert time. Enforce unique stable bank IDs when available; otherwise flag fingerprint matches for review rather than silently discarding legitimate identical purchases.
- States: CREATED, UPLOADED, PREVIEW_READY, QUEUED, PROCESSING, COMPLETED, PARTIALLY_COMPLETED, FAILED. Display processed/total/failed/skipped counts and downloadable error report. A repeated confirmation or message must not duplicate accepted rows.
- Initial proposed limits: 10 MiB/file and 50,000 rows, configurable; UTF-8 initially. Reject malformed or oversize files safely; sanitize CSV exports against spreadsheet formula injection.
- Acceptance: import a fixture containing valid rows, an invalid row and a duplicate; show clear outcome and safely replay the same job after a simulated worker failure.

### FR-09 — Reports
- Generate monthly income/expense, category, transaction history and budget reports as CSV and PDF.
- Support an on-demand background job and monthly scheduling. Report status: QUEUED, PROCESSING, COMPLETED, FAILED.
- Store artifacts privately; authorize each download and issue a short-lived signed URL. Reports contain period, currency, totals and missing-rate caveats.
- Acceptance: a report reconciles with the API's matching dataset and never includes another user's data.

### FR-10 — Notifications
- In-app notifications for import completion, report availability and budget thresholds. Email is opt-in; production delivery design uses a suitable verified-email channel (SNS for operational or confirmed subscriptions; consider SES for per-user transactional email).
- Notification payloads should not expose detailed financial data; deduplicate events and track delivery attempts.
- Acceptance: a scheduled report and budget threshold produce one visible notification despite repeated queue delivery; failed delivery can be retried.

### FR-11 — React web application
- Pages: sign-up/sign-in, dashboard, accounts, transactions/transfer/reversal, categories, budgets, analytics, import preview/status, reports, profile/settings.
- Desktop-first responsive layout, keyboard navigation, form labels, validation, loading/empty/error states, readable charts with accessible textual totals.
- Use stable API contracts, TanStack Query for server state, a decimal-safe display/validation strategy and secure identity-provider session handling.
- Acceptance: browser E2E journey from sign-in to account creation, transfer, budget view, CSV import and report download.

## 3. Engineering and operational requirements

| Area | Requirement |
| --- | --- |
| Data integrity | ACID writes, database constraints, stable money representation, immutable ledger and testable invariants |
| Reliability | Durable outbox, at-least-once messaging, idempotent handlers, bounded retries, DLQ and documented recovery |
| Security | JWT validation, OAuth/OIDC, user ownership, TLS in cloud, private storage/DB, least privilege, no secrets in Git or logs |
| Privacy | Synthetic demo data, scoped access, minimal logging, configurable artifact retention and documented account/data deletion policy before public use |
| API | REST /api/v1, OpenAPI, structured RFC 9457-style errors, stable pagination, validation |
| Performance | Paginated lists, measured query plans, streaming/batched import, no unbounded memory usage |
| Observability | Structured events, correlation IDs, health endpoints, request/import metrics, queue backlog and error alarms |
| Quality | Unit, PostgreSQL integration, queue/storage integration and frontend E2E tests; CI required for merged changes |
| Portability | Profile-based configuration; local operation precedes cloud deployment; pin dependencies and images |
| Cost | Budget alerts before provisioning, inspect cost estimates, clean up paid resources; alerts are not hard spending limits |

Performance targets for the demo (proposed, measured on documented hardware): p95 under 500 ms for common reads on a synthetic 10,000-transaction dataset, excluding background jobs. Measure import throughput rather than promise a cloud SLA.

## 4. Delivery and success

The twelve stages and exit gates are defined in [ROADMAP.md](ROADMAP.md). The architecture and API/data model baseline are in [ARCHITECTURE.md](ARCHITECTURE.md); concrete issues and status in [TASKS.md](TASKS.md). Change decisions through reviewed documentation/ADRs before implementation.

The project is complete when all FR-01–FR-11 journeys work locally and in a demonstration AWS environment, tests pass, deployment can be reproduced with Terraform and GitHub Actions, operational failure scenarios are demonstrated, and the repository explains the trade-offs. A passing demo is not a claim of production certification or financial regulatory compliance.
