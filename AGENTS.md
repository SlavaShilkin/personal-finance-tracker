# Instructions for coding agents

## Project intent

This repository is a learning and portfolio project for an experienced Java developer acquiring AWS skills. The human owner chooses each task and approves major design changes. Prefer small explainable increments over generating the entire application.

Read README.md, docs/PROJECT_SPECIFICATION.md, docs/ROADMAP.md, docs/ARCHITECTURE.md and docs/TASKS.md before implementing. Work only on the requested task ID. If documents conflict, explain the conflict and request a decision rather than silently changing the design.

## Working rules

- English source code, identifiers, public docs, comments and commit messages. Owner discussions may be Ukrainian.
- Inspect existing code and Git status before changes. Preserve unrelated work. Do not rewrite history, force-push, deploy, publish artifacts, or commit/push without the owner's instruction.
- Local-first; do not require AWS credentials for Stage 1 or incur AWS charges without explicit approval.
- Implement backend first. Add React screens incrementally when the respective APIs stabilize. Do not implement future stages in advance.
- Java 25, Maven, Spring Boot, PostgreSQL and Flyway; exact versions are pinned after checking compatibility and documenting the decision. Use existing conventions once established.
- Add dependencies only when justified; avoid speculative abstractions, microservices, Kubernetes or unnecessary frameworks.
- Keep shared finance business logic in core and runtime adapters in API/worker; use feature-based packages. External SDK calls behind ports. Avoid duplicated finance rules.
- Follow the approved specification. Document substantial design changes in an ADR and update related docs when accepted.

## Financial and security invariants

- BigDecimal / NUMERIC and decimal-string API contract; never use floating-point currency calculations.
- Accounts have fixed currencies after ledger activity. Balances derive from immutable signed entries. Atomic transfers, linked compensating reversals, deterministic idempotency and exact money tests.
- Validate ownership for every private read/write. Never trust a request user ID. Use JWT/OIDC resource-server integration; don't roll your own token issuer.
- Never store real bank statements, passwords, private keys, access tokens or AWS credentials in Git, fixtures or logs. Use synthetic data, least privilege and private storage.
- Durable job and outbox transaction; at-least-once queue delivery; deduplicated effects; acknowledge only after durable completion; bounded retries and DLQ.

## Quality gates

- New business behavior needs unit tests. Persistence, transactional, migration and ownership behavior needs real PostgreSQL integration tests against the local Docker Compose database.
- Messaging/storage use supported local integration tests and later real AWS smoke tests; emulators are not proof of cloud equivalence.
- Validate REST input and maintain OpenAPI contracts; errors must be consistent and avoid leaking data.
- Run the relevant build/lint/test commands. If not executable, report what failed or was not run; never fabricate successful checks.
- Use small, readable changes, sensible transaction boundaries and explicit failure paths. Prefer measured optimization to guesses.
- Keep README current when launch commands change. Do not mark tasks DONE until the owner accepts review evidence.

## Task workflow and handoff

Before edits, summarize task scope and intended files; identify ambiguities that affect architecture/security/cost. Implement the smallest accepted slice, add tests, inspect the diff and report:
1. task ID and changes;
2. files changed;
3. commands executed and actual results;
4. acceptance criteria covered/not covered;
5. design trade-offs or assumptions, remaining risks;
6. suggested next task (do not implement it until requested).

For independent review, share commit/PR links or a redacted diff plus test output with the owner. Never copy secrets or actual financial data into chat. External reviewers should distinguish source review from tests they did not execute.
