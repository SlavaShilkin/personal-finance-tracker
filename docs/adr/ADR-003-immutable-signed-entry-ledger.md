# ADR-003: Immutable signed-entry ledger and reversals

Status: Accepted by owner (DB-01)

## Context

Accounts need exact balances, atomic transfers, corrections without rewriting history, and strict separation between users. The project records movements in the user's own accounts; it does not model external counterparties as a full double-entry accounting system. DB-01 documents the model before DB-02 creates tables.

## Decision

Each posted operation has one `transactions` header and immutable `ledger_entries` in the same database transaction. A draft has a header but no entries. Every entry has a signed `NUMERIC` amount, one account, that account's currency, and the same owner as its transaction and account. A balance is the sum of all posted entries for one account; it is not stored as an authoritative mutable field. Negative balances are allowed.

| Operation | Entries and sign | Category |
| --- | --- | --- |
| INCOME | One positive entry in the receiving account | Required INCOME category |
| EXPENSE | One negative entry in the paying account | Required EXPENSE category |
| OPENING_BALANCE | One signed entry | None; excluded from income and expense |
| TRANSFER | Negative source entry and positive destination entry, in different owned accounts | None; excluded from income and expense |
| REVERSAL | An exact negation of every entry of one posted original, in the same accounts and currencies | Copy the original category when it has one; analytics use the original operation type |

For a same-currency transfer, the absolute source and destination amounts are equal. For a cross-currency transfer, store the actual booked source and destination amounts and a positive exchange rate in `transfer_details`. Do not sum unlike currencies or recompute either booked entry from the rate. Both entries, the header, and transfer details commit or roll back together. The account currency cannot change after its first entry; every new entry must match it.

A reversal has its own transaction date and `reverses_id` linking to the original. It copies and negates the original entries exactly, even if an account has since been archived. A unique non-null `reverses_id` permits one reversal per original. The use case permits reversal only of a posted, unreversed, non-reversal operation owned by the caller. The original and reversal entries remain in the balance. Analytics attribute the reversal's effect to its own date and the original operation type/category. A replacement is a separate new operation.

The application resolves the user from the validated identity and scopes every private read and write by `user_id`. It never accepts a request-supplied owner ID. Each owned table has `user_id`; composite foreign keys such as `(user_id, account_id) -> accounts(user_id, id)` and `(user_id, transaction_id) -> transactions(user_id, id)` prevent cross-user references even if application validation fails. `ledger_entries` also uses `(user_id, account_id, currency) -> accounts(user_id, id, currency)` so an entry cannot have a different currency from its account. Referenced composite columns need matching unique keys. A reversal uses `(user_id, reverses_id) -> transactions(user_id, id)`. Private lookups include owner scope and return 404 for absent or foreign IDs.

DB-02 should use database constraints for local facts (foreign keys, unique keys, positive booked transfer amounts, nonzero normal entries, valid status/type values) and make posted entries append-only at the database boundary. Multirow rules (entry count and signs, exact reversal negation, transfer pairing, category type, permitted state transitions) are checked in one finance use case and tested against PostgreSQL. Concurrent reversals rely on the unique `reverses_id` constraint as the final guard. Creation, transfer, and reversal will also use idempotency keys in TRX-05; a retry must not add entries.

## Consequences

- Account balance queries sum signed entries for a single owned account. Index `ledger_entries` by owner and account; add date-oriented indexes only for measured history and analytics queries.
- Posted operation details and entries cannot be edited or deleted. Draft headers may change until posting. Archival retains historical rows and permits reversal of their entries.
- The ledger has no balancing entry for external income or expense, and cross-currency transfer entries do not sum to zero. Reconciliation checks use the operation rules above rather than a universal zero-sum assertion.
- DB-02 implements the six core tables shown in the architecture diagram. Budgets, FX history, imports, idempotency records, and outbox tables arrive with their own tasks.

## Verification planned for DB-02 through DB-04 and finance tasks

PostgreSQL integration tests must reject cross-owner and currency-mismatched references, invalid precision, a second reversal, and mutation of posted entries; prove transfer rollback and exact balances including reversals. Finance unit tests must cover sign, scale, transfer, and reversal rules. DB-01 changes documentation only, so these checks are not claimed as passing yet.
