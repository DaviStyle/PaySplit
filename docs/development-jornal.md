## VER-001 — Spring Boot and MySQL Health Verification

Date: December 4, 2026
Status: Passed

Verified:

- Spring Boot Actuator health endpoint returns UP.
- MySQL datasource health indicator returns UP.
- MySQL server version 8.0.46.
- Disk space health indicator returns UP.
- Liveness and readiness states return UP.

Endpoint:
GET /actuator/health

Conclusion:
The application successfully connects to its configured MySQL database.
The local development environment is ready for feature implementation.

## VER-002 -- API Security and Wallet Endpoint Testing

### Security Configuration

Implemented Spring Security configuration for the REST API.

- Public endpoints: `/api/v1/health`, `/actuator/health`
- Protected endpoints: all other API routes
- HTTP Basic authentication enabled for development testing
- Form login disabled
- CSRF disabled for the stateless Basic Auth REST API

### Authentication

Configured development credentials through environment variables rather than hardcoding the password.

### Wallet API

**Endpoint:** `POST /api/v1/wallets`

**Purpose:** Create a savings wallet.

**Parameters:**

- `name`: Wallet name
- `currency`: Currency code

**Example request:**
`POST http://localhost:8080/api/v1/wallets?name=Emergency%20Fund&currency=NGN`

**Authentication:** HTTP Basic Auth

**Test result:** Successful — HTTP 200 OK

**Example response:**

```json
{
  "name": "Emergency Fund",
  "currency": "NGN",
  "active": true,
  "createdAt": "2026-12-04T15:28:25.1693131",
  "id": 2
}
```

### Wallet Listing

**Endpoint:** `GET /api/v1/wallets`

**Purpose:** Retrieve existing wallets.

**Authentication:** HTTP Basic Auth

**Test result:** Previously successful. A subsequent request appeared to remain loading and requires further investigation.

### Security Debugging

Encountered HTTP 401 Unauthorized during initial Postman testing.

Investigated authentication credentials and Spring Security configuration. CSRF protection was identified as a possible blocker for POST requests and disabled for the current REST API configuration.

After updating the configuration and restarting the application, wallet creation succeeded.

### Current Status

- Spring Boot application starts successfully.
- MySQL connection is healthy.
- Basic authentication is configured.
- Wallet creation endpoint works.
- Wallet listing endpoint requires a final loading/response check.

## Milestone: Wallet API Foundation and Validation

**Date:** December 4, 2026

### Implemented

- Created the `Wallet` JPA entity with ID, name, currency, active status, and creation timestamp.
- Created `WalletRepository` for database persistence.
- Implemented `WalletService` to create and retrieve wallets.
- Implemented `WalletController` with:
  - `POST /api/v1/wallets` — create a wallet.
  - `GET /api/v1/wallets` — retrieve all wallets.
- Configured Spring Security with HTTP Basic authentication.
- Connected Spring Boot to the local MySQL `paysplit` database.
- Created `CreateWalletRequest` DTO with validation:
  - Wallet name is required and limited to 100 characters.
  - Currency is required and must be a 3-letter uppercase code.
- Updated wallet creation to accept JSON request bodies and validate incoming data.
- Tested wallet creation and retrieval successfully using Postman.

### Lessons Learned

- Spring Boot must be restarted when changes aren't picked up by the running application.
- DTOs separate incoming API data from database entities.
- `@Valid` activates validation annotations on request objects.
- HTTP status codes help distinguish authentication errors from invalid requests.

### Current Limitations

- Currency validation checks format, not actual currency support.
- Wallet ownership and user-specific authorization are not implemented yet.
- Duplicate wallet names are currently allowed.
- Wallet balances and ledger entries are not implemented yet.

### Next Steps

- Improve API validation error responses.
- Implement wallet ownership and authorization.
- Introduce beneficiary management.
- Implement split rules and deterministic allocation logic.
- Build the double-entry ledger and transaction workflow.

## Beneficiary Management API

**Status:** Implemented and tested  
**Date:** December 4, 2026

### Overview

Implemented beneficiary management functionality to allow users to register bank accounts as potential payout destinations.

### Implemented Components

- `Beneficiary` — JPA entity storing beneficiary details.
- `BeneficiaryRepository` — Database persistence through Spring Data JPA.
- `BeneficiaryService` — Handles beneficiary creation and retrieval.
- `CreateBeneficiaryRequest` — Validates incoming beneficiary data.
- `BeneficiaryResponse` — Provides beneficiary details while masking account numbers.
- `BeneficiaryController` — Exposes REST API endpoints.

### API Endpoints

- `POST /api/v1/beneficiaries` — Creates a beneficiary.
- `GET /api/v1/beneficiaries` — Retrieves registered beneficiaries.

### Validation and Security

- Beneficiary name is required and limited to 100 characters.
- Bank name, bank code, account number, and currency are required.
- Account number must contain exactly 10 digits.
- Currency must be a 3-letter uppercase code.
- Account numbers are masked in API responses.

### Testing Results

- POST request successfully created a beneficiary with HTTP 201 Created.
- GET request successfully retrieved beneficiary records with HTTP 200 OK.
- Database persistence confirmed.
- Account number masking verified in the response.

### Current Limitations

- Beneficiaries are not yet associated with individual authenticated users.
- Bank account details are not yet encrypted at rest.
- Bank account verification is not yet integrated with a payment provider.
- Full production-grade authorization and ownership checks remain pending.

## Split Rule Management API

**Status:** Implemented and initial testing successful  
**Date:** December 5, 2026

### Overview

Implemented the initial Split Rule management functionality. The API allows users to define how incoming salary funds should be allocated to a wallet or bank beneficiary.

### Implemented Components

- `SplitRule` — JPA entity representing allocation rules.
- `SplitRuleType` — Enum representing rule types such as FIXED and PERCENTAGE.
- `SplitRuleRepository` — Database persistence.
- `CreateSplitRuleRequest` — Request DTO with validation.
- `SplitRuleResponse` — Response DTO.
- `SplitRuleService` — Creation, destination validation, and retrieval logic.
- `SplitRuleController` — REST API endpoints.

### API Endpoints

- `POST /api/v1/split-rules` — Create a split rule.
- `GET /api/v1/split-rules` — Retrieve split rules.

### Validation

- Rule name and type are required.
- Amount must be positive.
- Percentage allocation cannot exceed 100%.
- Exactly one destination must be selected.
- The selected wallet or beneficiary must exist.

### Testing

- Percentage split rule creation tested successfully.
- HTTP 201 Created received.
- MySQL persistence confirmed.
- Wallet destination accepted with beneficiary ID set to null.

### Known Limitations

- Rules are not yet associated with individual users.
- Allocation execution engine is not implemented.
- Total percentage allocation across multiple rules is not yet validated.
- Fixed and percentage rules have not yet been tested through actual salary allocation.
- Automated execution, ledger posting, and payment provider integration remain pending.

## Salary Allocation Engine

### Overview

Implemented the Salary Allocation Engine, the core component responsible for calculating how an incoming salary is distributed across configured split rules.

The engine calculates allocations but does not execute bank transfers or move funds.

### Components Implemented

- `AllocationRequest.java` — represents the salary amount used for allocation calculations.
- `AllocationResult.java` — represents the salary, total allocated amount, remaining balance, and allocation breakdown.
- `AllocationItem.java` — represents an individual allocation generated from a split rule.
- `AllocationEngine.java` — performs the allocation calculations.
- `AllocationService.java` — retrieves saved split rules and passes them to the engine.
- `AllocationController.java` — exposes the calculation through a REST endpoint.

### Calculation Logic

- Salary amounts are represented in kobo to avoid floating-point monetary calculations.
- Fixed split rules allocate their configured amount.
- Percentage split rules use basis points, where 10000 represents 100%.
- Percentage allocations are calculated against the original salary.
- Percentage calculations use integer arithmetic and round down to the nearest kobo.
- Inactive rules are skipped.
- The engine calculates total allocation and remaining salary.
- The engine rejects allocations exceeding the available salary.

### API Endpoint

`GET /api/v1/allocations/calculate?salaryAmount={amount}`

### Error Handling

During implementation, the AllocationEngine was initially not registered as a Spring bean. Adding `@Component` allowed Spring to inject it into AllocationService.

An over-allocation test initially returned HTTP 500 because the IllegalArgumentException was not handled as a client error. The controller was updated to translate the exception into HTTP 400 Bad Request.

### Current Limitations

- The allocation engine does not execute actual transfers.
- User-specific split rule ownership has not yet been implemented.
- Destination validation and financial transaction recording require further work.
- A standardized API error response format is still pending.

### Status

Implemented and tested locally using Postman.

## Wallet Transactions and Ledger

### Implemented

- Wallet credit operation
- Wallet debit operation
- Automatic wallet balance updates
- Transaction record creation
- Ledger entry recording
- Transaction references
- Balance after each movement
- Wallet transaction history endpoint

### API Endpoints

- POST `/api/v1/wallet-transactions/{walletId}/credit?amount={amount}`
- POST `/api/v1/wallet-transactions/{walletId}/debit?amount={amount}`
- GET `/api/v1/wallet-transactions/{walletId}/history`

### Testing

Tested successfully using Postman.

- Credit request returned HTTP 200.
- Debit request returned HTTP 200.
- Wallet balance updated correctly.
- Ledger history returned transaction references, entry types, amounts, and balance after movement.

### Current Limitations

- Wallet movements are currently simulated internally.
- Real payment provider integration is not implemented.
- The ledger is not yet a full double-entry accounting system.
- User ownership and production-grade transaction authorization remain incomplete.

### Next Feature

Salary processing workflow connecting split rules, allocation calculations, wallet credits, and transaction records.

## Salary Processing and Idempotency

### Features Implemented

- Salary allocation through the split rule engine.
- Automatic wallet credits for wallet-based allocation destinations.
- Salary processing API endpoint.
- Persistent idempotency records stored in MySQL.
- Duplicate requests using the same idempotency key do not execute wallet credits again.
- Reusing an idempotency key with a different salary amount returns a conflict response.

### API Endpoint

`POST /api/v1/salary/process?salaryAmount=50000000`

Required header:
`Idempotency-Key: salary-dec-001`

### Testing

- Salary processing returns allocation details.
- Repeating a request with the same idempotency key does not credit the wallet twice.
- Wallet balance was checked through the wallets API.

### Limitations

- Salary deposits are currently simulated through an API request.
- Actual bank/provider integration is not yet implemented.
- Beneficiary payouts are not yet executed by salary processing.
- Idempotency currently protects sequential retries; concurrent duplicate requests still require stronger handling.

## Salary Webhook Duplicate Event Protection

Implemented persistent duplicate salary event protection.

### Changes

- Added `ProcessedSalaryEvent` entity.
- Added `ProcessedSalaryEventRepository`.
- Updated `SalaryProcessingService` to check existing salary event IDs.
- Added database persistence for processed webhook events.
- Prevented repeated wallet credits and payout creation for sequential duplicate events.
- Added event amount validation to prevent reuse of an event ID with a different salary amount.
- Updated salary processing controller to supply a consistent event ID.

### Testing

- Maven compilation successful.
- Postman webhook request returned HTTP 200 OK.
- Repeated event returned HTTP 200 OK without duplicate processing.
- Reusing an event ID with a different amount was rejected.

### Limitations

- Conflict currently produces HTTP 500 instead of HTTP 409.
- Webhook provider signature verification is not implemented.
- Concurrent webhook retry handling requires additional hardening.
- Current webhook integration is simulated.

### Status

Completed and manually tested.

## KYC Verification and Payout Restrictions

### Implemented

- Added KYC status enum: UNVERIFIED, PENDING, VERIFIED, REJECTED.
- Added persistent KYC record entity and repository.
- Added NIN and BVN submission request validation.
- Added KYC submission endpoint.
- Added KYC status endpoint.
- Added simulated verification flow.
- Integrated KYC status checks into payout creation.
- Blocked payouts when KYC is not verified.

### Testing

- Maven compilation successful.
- KYC submission tested successfully in Postman.
- KYC status endpoint tested.
- Payout creation after verification tested successfully.

### Limitations

- Verification is simulated.
- No external NIN/BVN provider integration.
- User ownership is not connected to real authentication.
- Current payout restriction uses a temporary assessment-level user ID assumption.

### Status

Implemented and manually tested.

## Milestone: Scheduled Salary Execution & Management

### Overview

Implemented scheduled salary processing, allowing salary processing jobs to be created for future execution and automatically executed when their scheduled time arrives.

### Features Implemented

- Create scheduled salary jobs with a salary amount and execution time.
- Validate that scheduled execution times are in the future.
- Generate unique idempotency keys for scheduled salary jobs.
- Automatically check for due jobs using Spring's scheduling mechanism.
- Execute due salary jobs through the existing SalaryProcessingService.
- Mark jobs as COMPLETED or FAILED after execution.
- Retrieve complete scheduled salary history.
- Retrieve pending scheduled salary jobs separately.

### Technical Implementation

- ScheduledSalary entity
- ScheduledSalaryRepository
- ScheduledSalaryService
- ScheduledSalaryController
- ScheduledSalaryRunner
- Spring `@EnableScheduling`
- Spring `@Scheduled(fixedRate = 60000)`

### API Endpoints

| Method | Endpoint                             | Description                   |
| ------ | ------------------------------------ | ----------------------------- |
| POST   | `/api/v1/scheduled-salaries`         | Schedule a future salary      |
| GET    | `/api/v1/scheduled-salaries`         | Retrieve all salary schedules |
| GET    | `/api/v1/scheduled-salaries/pending` | Retrieve pending schedules    |

### Execution Workflow

1. Client submits a salary amount and future execution time.
2. Backend validates the request.
3. A scheduled salary record is persisted with a unique idempotency key.
4. The scheduler checks for due jobs every 60 seconds.
5. Due jobs are processed through the existing salary processing service.
6. Job status is updated to COMPLETED or FAILED.
7. Schedule history remains available for retrieval.

### Testing

- Verified scheduled salary creation.
- Verified future execution time validation.
- Verified automatic scheduled execution.
- Verified completed schedule history retrieval.
- Verified pending schedule retrieval.
- Verified application startup and endpoint functionality.

### Limitations

- Salary execution is simulated internally and is not triggered by a real financial provider.
- Scheduler execution currently uses a single application instance.
- Production deployment requires stronger concurrency control, retry handling, and monitoring.

### Milestone Status

COMPLETED — Implemented, compiled, and tested.

## Reconciliation Engine

**Date:** December 5, 2026  
**Feature:** Transaction reconciliation  
**Status:** Implemented and tested manually through Postman

### Overview

Implemented a reconciliation engine to compare external transaction records against PaySplit's internal transaction records.

The engine identifies matching transactions, amount discrepancies, currency discrepancies, missing internal transactions, and duplicate external references.

### Features

- Matches external transactions using transaction references.
- Compares transaction amounts using integer minor units (kobo).
- Validates transaction currency.
- Detects external transactions without corresponding internal records.
- Detects duplicate external references within a reconciliation batch.
- Persists reconciliation results for audit and review.
- Exposes endpoints to retrieve reconciliation history and filter by status.

### API Endpoints

| Method | Endpoint                                 | Description                               |
| ------ | ---------------------------------------- | ----------------------------------------- |
| POST   | `/api/v1/reconciliation`                 | Reconcile an external transaction batch   |
| GET    | `/api/v1/reconciliation`                 | Retrieve reconciliation history           |
| GET    | `/api/v1/reconciliation/status/{status}` | Retrieve records by reconciliation status |

### Reconciliation Statuses

- `MATCHED` — Internal and external transaction amounts and currencies agree.
- `AMOUNT_MISMATCH` — Transaction amounts differ.
- `CURRENCY_MISMATCH` — Transaction currencies differ.
- `MISSING_INTERNAL` — External transaction has no matching internal record.
- `DUPLICATE_EXTERNAL` — External reference occurs more than once in the submitted batch.

### Technical Decisions

- Used transaction references as the reconciliation identifier.
- Used integer amounts in kobo to avoid floating-point financial calculations.
- Removed the database unique index on `external_reference` because duplicate external records must be recorded as reconciliation results rather than rejected by the database.
- Used a set to detect duplicate references within a submitted batch.
- Used a transactional service method to persist reconciliation results.

### Current Limitations

- External transaction records are supplied through the API rather than fetched from a live payment provider.
- Duplicate detection currently applies within an individual batch.
- Repeated reconciliation requests create additional history records.
- The engine does not yet identify internal transactions absent from the external statement.
- Full provider settlement reconciliation and automated discrepancy resolution are not implemented.

### Next Steps

- Improve reconciliation batch tracking and idempotency.
- Integrate provider transaction data.
- Extend reconciliation to detect internal-only transactions.
- Connect reconciliation results to the double-entry ledger.

## Paystack Sandbox Payment Integration

**Date:** December 5, 2026  
**Status:** Payment initialization implemented and checkout tested. Webhook processing pending public deployment.

### Objective

Integrate Paystack as an external payment provider to support salary payment collection through a hosted checkout flow.

### Implementation

- Added Paystack configuration using environment variables.
- Configured Paystack API base URL.
- Implemented payment initialization using Paystack's Transaction Initialize API.
- Added payment initialization endpoint:
  `POST /api/v1/paystack/initialize`
- Generated unique payment references for transactions.
- Implemented hosted checkout URL generation.
- Added webhook signature verification using HMAC SHA512 and the Paystack secret key.
- Added a webhook endpoint:
  `POST /api/v1/paystack/webhook`
- Webhook processing is designed to recognize successful Paystack charges and trigger salary processing.

### Testing

- Spring Boot application compiled successfully after updating Jackson 3 imports.
- Payment initialization endpoint was tested using Postman.
- Paystack hosted checkout opened successfully.
- A test card payment reached the success screen.
- Local database inspection confirmed that the payment had not yet triggered wallet crediting or salary processing.

### Current Limitation

The backend is running locally and is not publicly accessible. Paystack cannot deliver its webhook to localhost without a public tunnel or deployment.

### Next Steps

1. Deploy the backend to Railway.
2. Configure production-like environment variables and database connectivity.
3. Register the public webhook URL in the Paystack dashboard.
4. Verify webhook signatures and transaction details.
5. Confirm successful payments trigger salary allocation and ledger posting.
6. Test duplicate webhook delivery and idempotency.
7. Document the complete payment lifecycle.


---

# Phase 2: Completing the backend (December 6, 2026)

Times are Africa/Lagos (WAT). Failures from this phase are written up in full in `error.txt` (ERR-005 to ERR-012).

## 05:40 · Review of the starting point
The first versions of wallets, beneficiaries, split rules, the allocation engine, the ledger, salary pay-ins, KYC checks, the scheduler, reconciliation and Paystack were all in place. Gaps against the brief:
- Every request ran as `userId=1`, with HTTP Basic. There was no real sign-up or login, and no ownership checks.
- KYC was simulated and could auto-approve.
- Paystack pay-ins were credited from the webhook body without re-checking with Paystack.
- The ledger was single-entry. A reused reference with a different amount was accepted.
- A Paystack secret key was committed (ERR-005).
- The database was MySQL, but Neon (our free host) is Postgres.
- There were no automated tests.

## 06:00 · Decisions
- Switch to PostgreSQL and Flyway (TD-007) and to Java 21 (TD-006).
- Keep the package layout and the feature list. Rebuild money movement around a double-entry ledger (TD-008).
- Put providers behind interfaces with sandbox adapters (TD-014).

## 06:05–06:30 · Build
Built, in this order:
1. Auth: register, verify email, login, refresh, logout, password reset, admin seeding.
2. KYC with Dojah plus liveness, and tiered limits.
3. The dedicated virtual account.
4. Wallets, beneficiaries (encrypted account numbers) and rules.
5. The pure split engine, and split execution with the per-month lock.
6. Payouts with retries, webhooks, reconciliation.
7. Transactions, receipts, statements, notifications, the admin API and the audit log.

## 06:32 · First compile
Failed (ERR-007): an old ledger service referenced deleted classes. I removed it, and the build compiled.

## 06:33 · First end-to-end run (`scripts/smoke-test.sh`, real Postgres, sandbox providers)
The core flow worked on the first try:
- A ₦600,000 salary split into 10% tithe (₦60,000), ₦100,000 to Mum and ₦200,000 to savings, leaving ₦240,000 in salary.
- The second "run now" returned 409.
- The trial balance was balanced.

The run also exposed three problems:
- **ERR-008:** the statement range in the script was too wide. This was a test bug.
- **ERR-009:** the same NIN was reused across runs. The protection was working; it was test data.
- **ERR-010:** an audit insert ran inside a read-only transaction, giving a 500. This was a real bug, now fixed.

## 06:36 · Restart test
After an app restart, the salary account stayed NOT_PROVISIONED (ERR-011). The sandbox numbered accounts from an in-memory counter. Fixed, and added a self-healing provisioning retry job.

## 06:37 · Smoke test after fixes: 17/17 steps pass
Sign-up, email verification, KYC (identity + liveness), salary account ACTIVE, wallets, beneficiary, rules, preview, salary pay-in, automatic split COMPLETED, second run 409, dashboard, history, trial balance balanced, CSV and PDF statement, PDF receipt, another user gets 404, no token gets 401.

## 06:55 · Automated tests: 20/20 pass on H2 and on real PostgreSQL
- `AllocationEngineTest` (10 unit tests).
- `PaySplitFlowTest` (9 end-to-end tests through the HTTP API). Highlights:
  - 8 parallel "run now" calls produce exactly 1 split.
  - A duplicate webhook is credited once.
  - A tampered webhook amount is rejected.
  - A failed transfer and a bank reversal both return the money.
  - The ledger rejects unbalanced or conflicting entries.
- Also confirmed by hand that Postgres refuses `UPDATE journal_lines` (append-only trigger).

## 07:05 · Sandbox profile was git-ignored (ERR-012)
Renamed the `local` profile to `sandbox` so reviewers get it.

## 07:15 · Production configuration boot test
Started the packaged jar with `PAYMENTS_PROVIDER=paystack` and `KYC_PROVIDER=dojah` (dummy keys) against Postgres: health UP, 49 paths in the OpenAPI spec.

## 07:45 · API documentation accuracy check
Wrote `scripts/check-api-docs.py`. It calls every documented operation on the running API and compares the status codes and response fields with the live OpenAPI spec. All 59 operations were exercised. Findings, all fixed:
1. `401` responses had an **empty body**, although the docs promise the `ErrorResponse` shape. The security layer now returns the same JSON error shape (`UNAUTHORIZED` / `FORBIDDEN`).
2. Error responses (400/401/403/404/409/422/429) were **not documented at all**; Swagger only showed the success case. They are now added to every operation, with the `ErrorResponse` schema.
3. Six endpoints returned untyped maps, so Swagger showed no fields: data export, test pay-in, unread count, trial balance, reconciliation run and the webhook ack. They now return typed records.
4. Null fields are omitted from responses (`non_null`). This is now stated in the API description.

After the fixes: every status code returned is documented, no response has undocumented fields, and the tests are still 20/20.

## Docs and delivery
- README rewritten: features mapped to the brief, how to run, how to test, money rules, known limits.
- Added `docs/tool-choice.md`, `docs/architecture/system-design.md` and `docs/setup/deploy-neon-render.md`.
- Added the Postman collection, the `openapi.json` export, `.env.example`, `render.yaml`, and a Java 21 Dockerfile (non-root).
- Removed the obsolete MySQL setup guide.

## 07:10 · Postman collection run with Newman: 33/33 pass
- Added a status-code check to every request in the collection.
- Ran the whole collection with Newman against the live API (real Postgres, sandbox providers): 33 requests, 33 assertions, 0 failures, average 39 ms.
- The results table is in `docs/api/postman-testing.md`.
- Also fixed the liveness request's example selfie (a placeholder text would not be valid base64) and renamed the admin pay-in request to say it is labelled `ADMIN_TEST`.

## 07:35 · Readable API reference + requirements checklist
- Added `docs/api/api-reference.md`: every one of the 59 endpoints with auth, parameters, request fields and rules, a working example body, response fields and errors. It is generated from the OpenAPI spec by `scripts/gen-api-reference.py`, so it can't drift from the code.
- Fixed a spec inaccuracy found while generating it: validation helper methods (`singleDestination`, `percentageInRange`, `passwordConfirmed`, `phoneValidForCountry`) appeared as request fields in the spec. They are now hidden from JSON (`@JsonIgnore`), and the validation itself still works (checked: mismatched passwords → 400 with `fieldErrors.passwordConfirmed`).
- Every example body in the reference was checked against its schema: no unknown fields, no missing required fields.
- Added `docs/requirements-checklist.md`, which maps each line of the role brief to the code and to the test that proves it.
- Docs check re-run: 59/59 endpoints match. Tests: 20/20.

## 08:48 · Live on Render + Neon
- Neon project `paysplit` in AWS US East 2 (Ohio). Using the direct host (not `-pooler`), because Flyway's lock and `SELECT ... FOR UPDATE` need a real session.
- Render web service (Docker, free plan), with the same region as the database.
- Secrets were generated locally with a cryptographic random generator and set only in Render's Environment.
- First start failed with a wrong database password (ERR-015). Fixed by resetting the Neon password.
- The second deploy is **Live**: Flyway created the schema in Neon on the first start, and the admin account was seeded.
- KYC currently runs with `KYC_PROVIDER=sandbox` until the Dojah sandbox keys are added.

## 09:20 · Live API checked end to end
- Fixed `PUBLIC_BASE_URL` on Render (it held a placeholder), so Swagger's server box now shows the Render URL.
- Logged in as admin on the live API and called `GET /api/v1/admin/ledger/trial-balance`: 200, empty (no money has moved yet).
- Security headers confirmed on the live response: HSTS, CSP, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`.
- Set the Paystack test webhook URL to `https://paysplit-api-cmat.onrender.com/api/v1/webhooks/paystack`.

## 09:36 · Dojah keys blocked: KYC stays on the sandbox adapter
- Dojah's sign-up rejects Gmail ("Please use a work email"), so no sandbox keys before the deadline (ERR-016).
- The live deploy keeps `KYC_PROVIDER=sandbox`. The Dojah adapter is in the code and switches on with env vars only.
- README, the requirements checklist and the deploy guide now state this plainly.

## 10:21 · Live rehearsal before recording the demo
- Auth on the live API: register → code from Render logs → verify → login, all as expected. (A first Postman Runner run failed after Register because the code had not been filled in yet; one request at a time is the right way.)
- KYC: liveness was refused with `KYC_IDENTITY_FIRST` because the name-match check rejected the sandbox's fixed "Test User" identity (ERR-017). Fixed by matching the profile name; `KYC_REQUIRE_NAME_MATCH=false` set for the sandbox demo.
- Salary account: Paystack answered "Dedicated NUBAN is not available for your business" (ERR-018). The demo switches to `PAYMENTS_PROVIDER=sandbox`; the docs now say so.

