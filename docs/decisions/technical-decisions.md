# PaySplit Technical Decisions

This document records significant technical decisions made during the development of PaySplit.

Decisions may be revised as the project evolves. Changes should include a reason and the impact on the system.

## TD-001: Java as the Primary Language

**Status:** Accepted

**Decision:** Use Java as the primary backend programming language.

**Reasoning:**

- Java provides strong typing and mature backend development capabilities.
- Its object-oriented features support clear separation of responsibilities.
- It offers a broad ecosystem for security, persistence, testing, and API development.
- It my most experinced language among most.

## TD-002: Spring Boot as the Backend Framework

**Status:** Accepted

**Decision:** Use Spring Boot to build the PaySplit REST API.

**Reasoning:**

- It provides an established foundation for REST API development.
- It integrates with database persistence, validation, security, and testing tools.
- It supports modular application design and maintainable backend services.

## TD-003: MySQL as the Relational Database

**Status:** Superseded by TD-007 (PostgreSQL on Neon)

**Decision:** Use MySQL as the primary relational database.

**Reasoning:**

- It is familiar to me (the developer).
- It supports relational data modeling and transactional operations.
- It provides a foundation for storing users, wallets, beneficiaries, rules, and financial records.

## TD-004: Maven as the Build Tool

**Status:** Accepted

**Decision:** Use Maven for dependency management, building, and testing the application.

**Reasoning:**

- It provides a standardized project structure.
- It manages external dependencies.
- It supports repeatable builds and automated testing.

## TD-005: REST API with OpenAPI Documentation

**Status:** Accepted

**Decision:** Build a REST API documented using OpenAPI.

**Reasoning:**

- The frontend must consume the backend through a clearly defined API.
- OpenAPI provides a structured contract describing endpoints, requests, and responses.
- API documentation supports independent frontend and backend development.


## Payment Provider Integration: Paystack

### Decision
Paystack was selected as the initial payment provider for the PaySplit sandbox integration.

### Rationale
- Provides a hosted checkout experience.
- Supports transaction initialization through a REST API.
- Supports transaction references for payment identification.
- Provides webhook notifications for transaction events.
- Supports test-mode transactions for development and assessment demonstrations.

### Integration Approach
PaySplit initializes transactions through the Paystack API and returns the hosted checkout URL to the client.

Payment event notifications are received through a webhook endpoint. The backend validates the webhook signature before handling successful charge events.

### Security Considerations
- Secret keys are configured through environment variables.
- Secret keys must not be committed to source control.
- Webhook signatures must be validated.
- Payment references must be idempotently processed.
- Payment amounts and transaction status must be verified before financial processing.

### Limitations
The current implementation is a sandbox assessment integration, not a production-ready financial system.

Further work includes provider-side transaction verification, persistent payment intents, authenticated user ownership, secure reconciliation, and deployment-based webhook testing.

---

# Decisions made while completing the backend (December 6, 2026)

## TD-006: Java 21 LTS instead of Java 24/25
**Status:** Accepted
**Decision:** Target Java 21 in `pom.xml` and Docker.
**Reasoning:** It is LTS and supported by the Docker images and free hosts. The JDK 24/25 download was blocked in the build environment (error.txt ERR-006). No code needs newer features.

## TD-007: PostgreSQL (Neon) instead of MySQL
**Status:** Accepted
**Decision:** Use PostgreSQL 16 everywhere, with Neon as the free hosted database.
**Reasoning:** Row locks (`FOR UPDATE`), strict read-only transactions, unique constraints and triggers (append-only ledger) are the safety net for money correctness. Neon is free and pairs with Render.
**Impact:** The schema was rewritten as Flyway migrations (`db/migration/common`, plus vendor folders for Postgres-only parts such as triggers).

## TD-008: Double-entry ledger as the source of truth
**Status:** Accepted
**Decision:** Every money movement is a balanced journal entry (debits = credits). Balances are calculated from journal lines and are never stored in a column.
**Reasoning:** A stored balance can drift from history; a derived balance cannot. A trial balance proves correctness at any time.
**Details:**
- Entries are immutable (Hibernate `@Immutable` plus Postgres triggers).
- Each reference is unique, with a payload hash: the same reference with a different amount is rejected (409).

## TD-009: Integer minor units and basis points
**Status:** Accepted
**Decision:** Store amounts as `long` kobo and percentages as basis points (1000 = 10%). Percentages round **down**, and the remainder stays in salary.
**Reasoning:** No floating-point error, and the engine can never allocate money that does not exist.

## TD-010: Pure split engine
**Status:** Accepted
**Decision:** `AllocationEngine` is a static, pure function. It has no database, no clock and no Spring.
**Reasoning:** It is easy to unit-test and reason about. The same input always gives the same output.
**Ordering:** priority, then creation time, then id. If a rule can't be fully covered, it is skipped with INSUFFICIENT_FUNDS (all or nothing per rule), and lower-priority rules can still be paid.

## TD-011: No double runs, enforced by the database
**Status:** Accepted
**Decision:** `split_runs` has a unique `(user_id, cycle_key)`, where cycle_key is `YYYY-MM` in the user's timezone. Before checking, the user's salary ledger account is locked with `SELECT ... FOR UPDATE`.
**Reasoning:** The scheduler, the pay-in webhook and the "run now" button can all fire at once. The lock serialises them, and the constraint is a backstop. Tested with 8 concurrent calls: exactly one split.

## TD-012: Payouts: deterministic reference, call the provider outside the transaction
**Status:** Accepted
**Decision:** The transfer reference is `pspl-r{run}-b{beneficiary}`.
- A payout is claimed with an atomic UPDATE, then Paystack is called outside any database transaction, then the result is applied under a row lock.
- Timeouts are retried with the **same** reference (Paystack rejects duplicates), with exponential backoff, up to 5 attempts.
- If the outcome is still unknown, the money stays held and reconciliation decides.
**Reasoning:** Never hold a database transaction open across a network call, and never risk paying twice.

## TD-013: Never trust a webhook body
**Status:** Accepted
**Decision:**
- Verify the HMAC-SHA512 signature.
- Deduplicate by payload hash.
- Re-fetch the transaction from Paystack (`/transaction/verify/{ref}`) and require the amount, currency and customer to match before crediting.
- Errors return 500 so Paystack retries; this is safe because processing is idempotent.

## TD-014: Ports and adapters for providers
**Status:** Accepted
**Decision:** `PaymentProvider`, `VerificationProvider` and `EmailSender` are interfaces. Production uses Paystack, Dojah and Resend. Tests and demos use sandbox adapters, which are selected only by env var and clearly labelled.
**Reasoning:** The full flow runs offline and deterministically in tests. KYC can never silently auto-approve in production.

## TD-015: Dojah for KYC (NIN/BVN + liveness)
**Status:** Accepted
**Reasoning:** One sandbox API covers ID lookup and selfie match. ID numbers are stored only as an HMAC (to block one identity verifying several accounts) plus the last 4 digits.

## TD-016: JWT access tokens + rotating refresh tokens
**Status:** Accepted
**Decision:** HS256 access tokens (15 min) carrying `sub` = user id and `roles`. Refresh tokens are opaque and random, stored hashed, and rotated on every use. Logout revokes the refresh token.
**Reasoning:** The API is stateless, and every query is scoped by the id in the token. This replaces the earlier hard-coded `userId=1` and HTTP Basic.

## TD-017: Render (Docker) for hosting
**Status:** Accepted
**Reasoning:** Free, deploys from GitHub, has health checks and HTTPS. Trade-off: the free tier sleeps when idle (see README "Known limits").

## TD-018: Sensitive data protection
**Status:** Accepted
**Decision:**
- Beneficiary account numbers are encrypted with AES-256-GCM (`DATA_ENCRYPTION_KEY`).
- NIN/BVN are stored as HMAC-SHA256 only.
- Passwords use BCrypt(12).
- Email codes and refresh tokens are stored hashed.
- Logs never contain secrets or full identifiers.
