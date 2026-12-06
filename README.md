# PaySplit API

PaySplit gives each verified user a dedicated salary account (a Paystack dedicated virtual account). When salary lands, PaySplit splits it automatically according to the user's rules: a percentage or a fixed amount, to an internal savings wallet or to a bank beneficiary. Every kobo is tracked in a double-entry ledger.

- **Live API:** `https://<your-render-service>.onrender.com`. Swagger UI is at `/swagger-ui.html` and the OpenAPI JSON at `/v3/api-docs`.
- **API reference (readable, every endpoint):** [`docs/api/api-reference.md`](docs/api/api-reference.md)
- **OpenAPI file:** [`docs/api/openapi.json`](docs/api/openapi.json)
- **Requirements checklist (brief → code → proof):** [`docs/requirements-checklist.md`](docs/requirements-checklist.md)
- **Postman collection:** [`docs/api/PaySplit.postman_collection.json`](docs/api/PaySplit.postman_collection.json), with a guide in [`docs/api/postman-testing.md`](docs/api/postman-testing.md)
- **Why each tool was chosen:** [`docs/tool-choice.md`](docs/tool-choice.md)
- **How it works inside:** [`docs/architecture/system-design.md`](docs/architecture/system-design.md)
- **Deploy guide (Neon + Render):** [`docs/setup/deploy-neon-render.md`](docs/setup/deploy-neon-render.md)
- **Failure log:** [`error.txt`](error.txt). **Build journal:** [`docs/development-jornal.md`](docs/development-jornal.md)

## Stack

| Concern | Choice |
|---|---|
| Language / framework | Java 21 (LTS), Spring Boot 4.2 |
| Database | PostgreSQL 16 (Neon in production), Flyway migrations |
| Auth | JWT access tokens (15 min), rotating refresh tokens (14 days), BCrypt passwords, email verification codes |
| Payments | Paystack, test mode: dedicated virtual accounts, transfers, webhooks |
| KYC | Dojah sandbox: NIN/BVN lookup plus selfie liveness match |
| Email | Resend (or a console logger in development) |
| Docs | springdoc-openapi (Swagger UI) |
| Tests | JUnit 5, Spring Boot Test, MockMvc, H2 in PostgreSQL mode or a real Postgres |
| Hosting | Render (Docker, free tier) plus Neon Postgres (free tier) |

## Features (mapped to the brief)

| Brief requirement | Where it lives |
|---|---|
| Sign up, email verification, login, password reset, sessions | `auth/` with JWT, refresh-token rotation, 6-digit codes (hashed, 15 min, 5 attempts) |
| KYC: NIN/BVN plus liveness, tiered limits | `kyc/`, with a Dojah adapter and a sandbox adapter; `EligibilityService` sets the limits |
| Dedicated salary account | `virtualaccount/` opens it automatically after KYC approval, with a scheduled retry |
| Wallets and beneficiaries | `wallet/`, `beneficiary/` (bank account checked with the provider; account numbers encrypted with AES-GCM) |
| Split rules (percentage or fixed, priority, draft/active/paused) | `splitrule/`, plus a preview endpoint |
| Split engine | `allocation/AllocationEngine`: pure and deterministic, rounds down, all-or-nothing per rule |
| Scheduler with no double runs | `scheduler/` triggers on pay-in, an hourly catch-up and a manual "run now"; a unique `(user, month)` constraint plus a row lock |
| Idempotent payouts with retries | `payout/`: deterministic reference, atomic claim, exponential backoff, max 5 attempts |
| Webhooks | `webhook/`: HMAC-SHA512 signature, dedupe, and every pay-in re-verified with Paystack before it is credited |
| Double-entry ledger | `ledger/`: balanced, immutable (Postgres triggers), idempotent by reference |
| Reconciliation | `reconciliation/`: scheduled sweep of stuck payouts, ledger self-check, statement upload |
| History, receipts, statements | `transaction/`: filters, PDF receipts, CSV/PDF statements |
| Notifications | `notification/`: in-app, plus email for important events |
| Admin | `admin/`: users, splits, payouts, trial balance, audit log, reconciliation |
| Security | Rate limiting, ownership checks on every query, audit log, no secrets in code, nothing sensitive in logs |

## Run it locally (about 5 minutes)

You need Java 21 and PostgreSQL. Maven comes with the repo as `./mvnw`.

```bash
# 1. Database
createuser -P paysplit          # password: paysplit
createdb -O paysplit paysplit

# 2. Run with the sandbox profile: fake Paystack and Dojah, emails printed to the console
SPRING_PROFILES_ACTIVE=sandbox DB_PASSWORD=paysplit ./mvnw spring-boot:run | tee app.log

# 3. Open http://localhost:8080/swagger-ui.html
#    Admin login: admin@paysplit.local / Admin#12345 (sandbox profile only)

# 4. Run the whole user journey in one go (17 steps)
LOG=app.log ./scripts/smoke-test.sh
```

To use the real sandboxes, drop the profile and set the variables from [`.env.example`](.env.example) (`PAYSTACK_SECRET_KEY`, `DOJAH_APP_ID`, `DOJAH_SECRET_KEY`, and so on).

## Tests

```bash
./mvnw test                                   # 20 tests, about 25 s, in-memory H2 (PostgreSQL mode)
TEST_DB_URL=jdbc:postgresql://localhost:5432/paysplit_test \
TEST_DB_USERNAME=paysplit TEST_DB_PASSWORD=paysplit ./mvnw test   # the same tests on real Postgres
```

What the tests cover: the brief's split example, rounding, priority order, duplicate webhooks, forged signatures, tampered amounts, 8 concurrent "run now" calls producing exactly one split, failed transfers and bank reversals returning money, cross-user access returning 404, and ledger balance and conflict rules.

## Money rules (the short version)

1. **Integers only.** Amounts are kobo (`long`), and percentages are basis points (`1000` = 10%). Percentages round **down**, and leftover dust stays in salary.
2. **Double entry.** Every movement is a balanced journal entry. Balances are calculated from journal lines and are never stored, so they can't drift.
3. **Idempotent everywhere.** Pay-ins are unique per provider reference. Ledger entries are unique per reference, and the same reference with a different payload gets a 409. Payout references are deterministic. Webhook payloads are deduplicated.
4. **Never trust a webhook.** The signature is checked, then the transaction is re-fetched from Paystack and the amount, currency and customer must match.
5. **One split per user per month,** enforced by the database, not just by code.

## Deploy

See [`docs/setup/deploy-neon-render.md`](docs/setup/deploy-neon-render.md). In short: create a Neon database, create a Render web service from this repo (Docker), set the env vars, then set the Paystack webhook URL to `https://<render-url>/api/v1/webhooks/paystack`.

## Known limits (honest list)

- Render's free tier sleeps after 15 minutes idle. Schedulers only run while it is awake, and the first request after a sleep takes about 30 to 50 seconds. A paid instance or an uptime pinger fixes this.
- The rate limiter is in-memory, which is fine for one instance. Use Redis when running several.
- **KYC on the live deploy uses the sandbox adapter** (`KYC_PROVIDER=sandbox`). The real Dojah adapter is built and switches on with `KYC_PROVIDER=dojah` plus Dojah sandbox keys, but Dojah's sign-up requires a business email, so keys could not be obtained before the deadline.
- **Payments on the live deploy use the sandbox adapter** (`PAYMENTS_PROVIDER=sandbox`). The Paystack adapter is built and was tested live against Paystack test mode: Paystack answered `"Dedicated NUBAN is not available for your business"`, because dedicated accounts are only enabled for registered businesses that Paystack has approved. Switching back is one env var (`PAYMENTS_PROVIDER=paystack`) once the feature is enabled. See `error.txt` ERR-018.
- Dojah's sandbox returns fixed test identities. The real name match is configurable (`paysplit.kyc.require-name-match`).
- In test mode, Paystack only provisions dedicated accounts on its `test-bank`, and only once Paystack has enabled the Dedicated NUBAN feature for the business.
