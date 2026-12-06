# Ledger API

[![CI](https://github.com/iqbalzainuddin/ledger-api/actions/workflows/ci.yml/badge.svg)](https://github.com/iqbalzainuddin/ledger-api/actions/workflows/ci.yml)

> A Java 21 / Spring Boot 4 REST API for USD accounts, deposits, and transfers, built to
> demonstrate transactional correctness, idempotency, and optimistic locking.

**Status:** Work in progress (v0.1). Portfolio project — not production-ready.
**Last verified:** 2026-12-04 with Temurin JDK 21.0.13.1, Maven 3.9.11, and PostgreSQL 18.7 in Docker.

## About this project

I built this as a deliberate practice project: a small domain where correctness is visible,
so the engineering process — requirements, design, tests, concurrency — is as much the point
as the feature set.

The API is deliberately unauthenticated and single-currency. Those are scope choices for v1,
not oversights; see [Scope and non-goals](#scope-and-non-goals).

## What this project demonstrates

Each item is visible in the code, the tests, or the commit history of this repository.

- **Requirements before code** — behaviour was specified with acceptance criteria before
  implementation, one requirement at a time.
- **TDD** — the commit history alternates a failing test with the implementation that makes
  it pass.
- **Real infrastructure in tests** — Testcontainers runs PostgreSQL; H2 is not used as a
  substitute.
- **Concurrency control** — JPA `@Version` optimistic locking, a 20-thread race test, and a
  test that pins two transfers to the same source version to force a conflict and then
  retries with the same idempotency key and payload.
- **Idempotent retries** — `Idempotency-Key`, a SHA-256 payload hash, a unique
  `(endpoint, idem_key)` constraint, response replay, and `409` when the same key is reused
  with a different payload.
- **Transactional money movement** — one transaction boundary per transfer, integer minor
  units, no negative balances, and ledger rows that are only inserted.
- **Independent verification** — tests read committed state with `JdbcTemplate` instead of
  trusting the API's own response.
- **Deterministic time** — an injected `Clock`; business code does not call `Instant.now()`.
- **Known limitations listed** — open gaps are stated below rather than hidden.

## Quick start

You need Docker. The Maven wrapper is included in the repository.

### Run with Docker Compose

```bash
docker compose up --build
```

This builds the application image, starts PostgreSQL 18, waits for it to become healthy, and
starts the API. Flyway creates the schema on startup.

The API listens on `http://localhost:8080`. The interactive API reference is at
`http://localhost:8080/swagger-ui.html`; the OpenAPI document is at `/v3/api-docs`.

The compose file uses development-only credentials (`ledger` / `ledger`). Stop and remove the
database volume with:

```bash
docker compose down -v
```

### Run the API on the host

Start only PostgreSQL:

```bash
docker compose up -d postgres
```

Then run the application with JDK 21:

```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/ledger
export SPRING_DATASOURCE_USERNAME=ledger
export SPRING_DATASOURCE_PASSWORD=ledger
./mvnw spring-boot:run
```

The image build packages the application without running tests. Use `mvn -B verify` as the
correctness gate.

## Architecture

```mermaid
flowchart LR
    C[Client] -->|JSON over HTTP| W[Spring MVC controllers]
    W --> S[Services and transaction boundary]
    S --> R[Spring Data JPA repositories]
    R --> P[(PostgreSQL 18)]
    F[Flyway migrations] --> P
```

- **Controllers** validate request bodies, map DTOs, and choose HTTP status codes.
- **Services** own the transaction boundary. A transfer debits the source, credits the
  destination, writes two ledger entries, records the transfer, and stores the idempotency
  record in one transaction.
- **Repositories** are Spring Data JPA interfaces. Accounts use `@Version` for optimistic
  locking.
- **PostgreSQL** is the only store. Flyway migrations run at startup.
- **Tests** start a real PostgreSQL container with Testcontainers and drive the API through
  `MockMvc`.

## API

All endpoints are under `/api/v1`. JSON is camelCase, timestamps are ISO-8601 UTC, and
unknown JSON fields are rejected.

| Method | Path | Required header | Success | Errors |
|---|---|---|---|---|
| `POST` | `/api/v1/accounts` | — | `201` | `400` invalid, `409` duplicate |
| `GET` | `/api/v1/accounts/{id}` | — | `200` | `404` not found |
| `POST` | `/api/v1/accounts/{id}/deposits` | `Idempotency-Key` | `201` | `400`, `404`, `409` |
| `POST` | `/api/v1/transfers` | `Idempotency-Key` | `201` | `400`, `404`, `409`, `422` |

Operational endpoints:

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/actuator/health` | Liveness and readiness |
| `GET` | `/swagger-ui.html` | Interactive API documentation |
| `GET` | `/v3/api-docs` | OpenAPI document |

### Example

Create two accounts:

```bash
curl -s -X POST http://localhost:8080/api/v1/accounts \
  -H 'Content-Type: application/json' \
  -d '{"externalId":"acct-demo-a"}'

curl -s -X POST http://localhost:8080/api/v1/accounts \
  -H 'Content-Type: application/json' \
  -d '{"externalId":"acct-demo-b"}'
```

```json
{"id":1,"externalId":"acct-demo-a","balanceMinorUnits":0,"currency":"USD","createdAt":"2026-12-04T03:45:58.736Z"}
{"id":2,"externalId":"acct-demo-b","balanceMinorUnits":0,"currency":"USD","createdAt":"2026-12-04T03:45:58.821Z"}
```

Deposit 1,000 cents into account 1:

```bash
curl -s -X POST http://localhost:8080/api/v1/accounts/1/deposits \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: deposit-demo-1' \
  -d '{"amountMinorUnits":1000}'
```

```json
{"depositEntryId":1,"accountId":1,"amountMinorUnits":1000,"balanceMinorUnits":1000}
```

Transfer 250 cents from account 1 to account 2:

```bash
curl -s -X POST http://localhost:8080/api/v1/transfers \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: transfer-demo-1' \
  -d '{"fromAccountId":1,"toAccountId":2,"amountMinorUnits":250}'
```

```json
{"transferId":1,"fromAccountId":1,"toAccountId":2,"amountMinorUnits":250,"status":"POSTED","createdAt":"2026-12-04T03:45:59.005Z"}
```

Read the balances back:

```bash
curl -s http://localhost:8080/api/v1/accounts/1
curl -s http://localhost:8080/api/v1/accounts/2
```

```json
{"id":1,"externalId":"acct-demo-a","balanceMinorUnits":750,"currency":"USD","createdAt":"2026-12-04T03:45:58.736Z"}
{"id":2,"externalId":"acct-demo-b","balanceMinorUnits":250,"currency":"USD","createdAt":"2026-12-04T03:45:58.821Z"}
```

Timestamps in responses vary per run. PostgreSQL stores microseconds, so a freshly created
account can show more fractional digits than a later read of the same account.

### Errors

Domain failures return `application/problem+json` with `type`, `title`, `status`, `detail`,
and a stable uppercase `code`:

```json
{
  "type": "https://example.com/problems/duplicate-account",
  "title": "Duplicate external id",
  "status": 409,
  "detail": "An account with externalId 'acct-demo-a' already exists.",
  "code": "DUPLICATE_ACCOUNT"
}
```

| Code | Status | When |
|---|---|---|
| `INVALID_REQUEST` | `400` | Bean Validation failure or unknown JSON field |
| `MISSING_IDEMPOTENCY_KEY` | `400` | Deposit or transfer without the header |
| `ACCOUNT_NOT_FOUND` | `404` | Unknown account id |
| `DUPLICATE_ACCOUNT` | `409` | `externalId` already exists |
| `IDEMPOTENCY_CONFLICT` | `409` | Same key, different payload |
| `INSUFFICIENT_FUNDS` | `422` | Transfer exceeds the source balance |

The full problem body is not complete yet: `instance` and `traceId` are not set. That is on
the roadmap.

### Idempotency

Deposits and transfers require an `Idempotency-Key` header.

- Same key and same payload: the stored response is returned and the operation runs once.
- Same key and different payload: `409` with `IDEMPOTENCY_CONFLICT`.
- The record is written after the operation succeeds, in the same transaction as the
  business writes.
- Keys are scoped to the endpoint and protected by a unique `(endpoint, idem_key)`
  constraint.
- A 24-hour expiry is stored, but expiry is not enforced on read and no purge job runs yet.
- Two concurrent first requests with the same key are not handled cleanly yet. One may fail
  with an error instead of receiving the replayed response. The normal retry path after the
  first request has completed does work.

### Concurrency

Accounts carry a JPA `@Version` column. Two transfers that read the same source balance
cannot both commit: the second update fails instead of overwriting the first. The 20-thread
test asserts the balance never goes negative and total debits never exceed the starting
balance.

An optimistic-lock failure currently surfaces as a server error rather than a `409`. Mapping
it to a stable problem response is on the roadmap. The client-side contract is to retry the
same request with the same idempotency key and payload.

## Design decisions

- **Optimistic locking instead of row locks.** Accounts use `@Version`. The common path
  stays lock-free, and a conflicting write fails rather than blocking. Trade-off: the losing
  request must be retried, and the HTTP mapping for that conflict is still pending.
- **Money as integer minor units.** USD is stored in cents in a `long`. No `double`, no
  `float`, no `BigDecimal` scale ambiguity. Trade-off: the API is USD-only and the currency
  is not stored in the database.
- **Problem Details errors.** Failures use `application/problem+json` with a stable `code`,
  so clients branch on a code instead of parsing prose. Trade-off: the body is not yet
  complete.
- **Database-backed idempotency.** The key is unique per endpoint, the payload is hashed
  with SHA-256, and a completed response is replayed. Trade-off: storing the serialized
  response couples replay to the current response shape, and in-flight duplicates are not
  solved yet.
- **Insert-only ledger entries.** The entity has no mutators, its fields are `updatable =
  false`, and there is no update or delete endpoint. Trade-off: this is enforced by the
  application, not by database privileges or a trigger.
- **Path versioning with deferred auth.** Endpoints live under `/api/v1`. Authentication is
  outside the v1 scope, so the service must not be exposed publicly without a gateway.
  Trade-off: `X-API-Key` is reserved but not implemented.

## Implemented step by step

Built incrementally, one requirement at a time. Each step started as a failing test followed
by the smallest implementation that made it pass; the commit history follows the same order.

| # | Milestone | Delivered | Test class |
|---|---|---|---|
| 1 | Project skeleton | Java 21, Spring Boot 4.2, PostgreSQL, Flyway, Testcontainers; application context starts | `LedgerApiApplicationTests` |
| 2 | Account creation | `POST /api/v1/accounts`; generated id, zero opening balance, duplicate and blank-id rejection | `AccountControllerTest`, `AccountDuplicateExternalIdTest` |
| 3 | Account reads | `GET /api/v1/accounts/{id}`; balance, currency and timestamp; `404` for unknown id | `AccountReadTest` |
| 4 | Deposits | `POST /api/v1/accounts/{id}/deposits`; positive-amount validation, balance update, one ledger row | `DepositControllerTest`, `DepositLedgerEntryTest` |
| 5 | Transfers | Atomic debit and credit, two ledger rows, insufficient-funds and same-account rejection | `TransferControllerTest`, `InsufficientFundsTest`, `TransferLedgerEntryTest` |
| 6 | Idempotency | Required `Idempotency-Key`, SHA-256 payload hash, response replay, `409` on key reuse with a different payload | `IdempotencyTest` |
| 7 | Concurrency | `@Version` optimistic locking, 20-thread no-negative-balance test, forced conflict with client retry | `TransferConcurrencyTest` |

## Maturity

| Area | State |
|---|---|
| Account create/read, deposits, transfers | Implemented and tested |
| Idempotent replay and payload conflict | Implemented and tested |
| Optimistic locking | Implemented and tested |
| Optimistic conflict mapped to HTTP `409` | Not implemented |
| Append-only through the API | Insert-only model; no API-level test yet |
| Full problem body (`instance`, `traceId`) | Partial |
| Amount ceiling | Not implemented |
| Authentication | Not implemented |
| Same-key in-flight duplicates | Not handled |
| Idempotency expiry enforcement | Not implemented |
| Metrics endpoint | Not exposed |
| Load and latency benchmark | Not measured |
| Outbox, rate limiter integration | Out of scope |

## Roadmap

Planned next, in rough order. Boxes are ticked only when the behaviour is implemented and
verified by a test or a measurement.

- [ ] Add an API-level test that proves existing ledger rows are never updated or deleted
- [ ] Complete the problem body with `instance` and `traceId`
- [ ] Map optimistic-lock conflicts to a stable `409` problem response
- [ ] Reject amounts above `999_999_999` minor units
- [ ] Confirm that `X-API-Key` can be added later without renaming request fields or parameters
- [ ] Handle concurrent requests that use the same idempotency key
- [ ] Enforce the 24-hour idempotency expiry and purge old records
- [ ] Expose and test `/actuator/metrics`
- [ ] Measure transfer latency at 50 req/s and publish reproducible numbers
- [x] Add a CI workflow
- [x] Pin image base tags
- [ ] Add a vulnerability scan

## Data model and limitations

This is a wallet-style ledger, not a general double-entry accounting system.

- `account.balance_minor_units` is the authoritative balance; `ledger_entry` rows are an
  audit trail written in the same transaction.
- A transfer writes one debit and one credit entry plus a `transfer` row. The entries are
  paired by service code and tests, not by a database relationship.
- A deposit writes a single entry and has no counter-account, so the books are not balanced
  in the accounting sense.
- USD only. The schema has no currency column; the API hardcodes `USD`.
- Entries are insert-only: there is no update or delete endpoint.
- Idempotency records store a 24-hour expiry, but nothing enforces it or deletes old rows.
- Foreign keys are not indexed beyond their primary keys. That is fine at this scale and
  would need attention in production.

A production general ledger would add a transaction header, postings linked to it, account
types, currency, reversal entries, and a database-enforced balanced-posting invariant.

## Tests

The suite runs against a real PostgreSQL container through Testcontainers. Docker must be
running.

```bash
./mvnw -B verify
```

Run a single test class:

```bash
./mvnw -B -Dtest=TransferConcurrencyTest test
```

Coverage by area:

- **Accounts** — `AccountControllerTest`, `AccountDuplicateExternalIdTest`,
  `AccountReadTest`: create, duplicate external id, blank id, zero balance, read, unknown id.
- **Deposits** — `DepositControllerTest`, `DepositLedgerEntryTest`: positive-amount
  validation, balance update, and the stored ledger row.
- **Transfers** — `TransferControllerTest`, `InsufficientFundsTest`,
  `TransferLedgerEntryTest`: atomic debit and credit, same-account rejection, insufficient
  funds, and both ledger rows.
- **Idempotency** — `IdempotencyTest`: required header, replay of the same key and payload,
  and conflict on a different payload.
- **Concurrency** — `TransferConcurrencyTest`: 20 threads against one balance, plus a forced
  optimistic-lock conflict followed by a retry.
- **Context** — `LedgerApiApplicationTests`: the application starts against PostgreSQL.

## Infrastructure actually run

- Temurin JDK 21.0.13.1, Maven 3.9.11.
- PostgreSQL 18.7 in Docker.
- `mvn -B verify`: 24 tests, 0 failures, 0 errors, 0 skipped (2026-12-04).
- The quick-start requests in this README were executed against the same setup on 2026-12-04.

## Performance

No load test has been run. There is no p95, throughput, or latency claim in this README. A
benchmark is on the roadmap, and numbers will be added only when they can be reproduced.

## Scope and non-goals

v1 is a wallet-style ledger, not a general double-entry accounting system. Building full
double-entry — journal headers, postings linked to them, internal cash accounts, and derived
balances — would be a different project, not a later increment of this one.

Out of scope for v1: full double-entry accounting, authentication and roles, FX and
multi-currency, outbox, rate-limiter integration, batch transfers, admin UI, and account
entry listing.

## License

[MIT](LICENSE)
