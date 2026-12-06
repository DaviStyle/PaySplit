# Tool choices and why

The brief asks for real sandbox integrations, money correctness, no double runs, and a free live deploy. Each choice below is the simplest tool that meets those needs, with the trade-off stated.

## Java 21 + Spring Boot 4

- **Why:** Java is my strongest language. Spring Boot gives me transactions (`@Transactional`), scheduling (`@Scheduled`), security (Spring Security, OAuth2 resource server for JWT), validation and OpenAPI almost for free. Those are exactly the parts this brief grades.
- **Why Java 21, not 24/25:** 21 is the current LTS. Docker base images and free hosts support it well, and nothing here needs newer language features. (See `error.txt` ERR-006.)
- **Trade-off:** it is heavier than Node or Go at startup and needs about 300 MB of RAM, which still fits Render's free 512 MB.

## PostgreSQL (Neon) instead of MySQL

- **Why:** money correctness leans on the database.
  - `SELECT ... FOR UPDATE` row locks serialise splits per user.
  - Unique constraints stop a double split, a double credit or a double payout even if the code has a bug.
  - Triggers make ledger rows append-only.
  - Postgres enforces read-only transactions strictly, which caught a real bug (ERR-010).
- **Why Neon:** a free hosted Postgres with no card required, which pairs with Render for the live deploy.
- **Trade-off:** I had started on MySQL. Switching cost a migration rewrite, which Flyway made cheap.

## Flyway

Every schema change is a versioned SQL file, so the local database, the test database and Neon all have exactly the same schema, and Hibernate only validates it (`ddl-auto=validate`). Nothing is ever auto-created in production.

## Paystack (test mode) for payments

- **Why:**
  - Nigerian-first.
  - Supports **dedicated virtual accounts** (the salary account the brief asks for).
  - Bank transfers to beneficiaries, with account-name resolution.
  - Signed webhooks.
  - A free test mode.
- **How it is used safely:**
  - Webhooks are HMAC-SHA512 verified, and every pay-in is re-fetched with `GET /transaction/verify/{ref}` before money is credited.
  - Transfers use our own deterministic reference, so retrying the same transfer can never pay twice.
- **Alternative considered:** Flutterwave. It is similar, but Paystack's dedicated-account docs and test mode were simpler to integrate in 3 days.

## Dojah (sandbox) for KYC

- **Why:** it covers NIN and BVN lookup **and** selfie liveness/face match against the ID photo in one API, with a free sandbox. That is the exact Nigeria KYC requirement.
- **Privacy:** NIN/BVN are never stored in plain text. We keep an HMAC (to stop one identity verifying many accounts) and the last 4 digits for display.
- **Alternatives considered:** Smile ID and Prembly. Both are good, but onboarding to their sandboxes takes longer.

## Ports and adapters (Sandbox adapters)

Payments, KYC and email each sit behind an interface (`PaymentProvider`, `VerificationProvider`, `EmailSender`). Production uses Paystack, Dojah and Resend. Tests and local demos use **clearly labelled** sandbox adapters, so the whole flow runs offline and deterministically. KYC never auto-approves in production: the sandbox KYC adapter is only active when `KYC_PROVIDER=sandbox`.

## JWT (Nimbus, HS256) + rotating refresh tokens

- **Why:** a stateless API that is easy for a frontend or mobile app.
- **Details:**
  - Access tokens are short (15 min).
  - Refresh tokens are random, stored only as a hash, and rotated on every use. A stolen refresh token stops working once the real user refreshes.
- **Trade-off:** an access token cannot be revoked before it expires, so we keep it short.

## Resend for email

A simple HTTP API with a free tier, so there is no SMTP setup. In development the `log` adapter prints emails to the console instead.

## OpenPDF for receipts and statements

An open-source (LGPL/MPL) PDF library with no licence cost and no external service.

## Render for hosting

- **Why:** a free Docker web service, deploys straight from GitHub, with health checks and HTTPS.
- **Trade-off:** the free tier sleeps after 15 minutes idle, so scheduled jobs only run while it is awake. The pay-in webhook wakes it, and the hourly catch-up covers the rest.

## Testing: JUnit 5 + MockMvc + H2 (PostgreSQL mode) or real Postgres

- The split engine is a pure function, so it has plain unit tests.
- The money flows are tested end to end through the real HTTP API, with the real schema and the sandbox adapters.
- The same tests run against a real Postgres by setting `TEST_DB_URL`. Concurrency is tested with 8 parallel "run now" calls.
