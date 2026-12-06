# Requirements checklist (Backend Engineer role brief)

Each requirement from the brief is listed with where it is implemented and how it was verified.

## API & engine

| Requirement | How PaySplit does it | Verified by |
|---|---|---|
| Sign up, sign in, sessions, password reset | `auth/`: register → 6-digit email code → login (JWT access token + rotating refresh token) → logout; forgot/reset password | `PaySplitFlowTest`, smoke test steps 1–3, Postman 1–5 |
| Every protected endpoint authorized | Spring Security: all routes need a token except auth/webhooks/docs; admin routes need `ROLE_ADMIN`; every query is scoped to the token's user id | `usersCannotSeeEachOthersData` (404 / 401 / 403) |
| KYC via the region's provider (NIN/BVN + liveness) | Dojah sandbox adapter (live deploy currently uses the sandbox adapter, see notes below): `GET /api/v1/kyc/nin` or `/bvn/full` lookup, then selfie match `POST /api/v1/kyc/{nin\|bvn}/verify` | KYC steps in smoke test and Postman |
| Disbursement blocked until verified | `EligibilityService.requireVerified` guards rule activation, splits, withdrawals, payouts | `unverifiedEmailCannotLogIn_andUnverifiedKycCannotActivateRules` |
| Tiered limits for unverified users | Tier UNVERIFIED/VERIFIED with single and daily transfer limits (`paysplit.limits.*`) | code review: `SplitExecutionService` marks over-limit transfers `LIMIT_EXCEEDED` (no automated test yet) |
| Dedicated collection account receives salary | Paystack dedicated virtual account per verified user, opened automatically after KYC (with a retry job) | smoke test step 6 (`ACTIVE`) |
| Pay-in triggers the split; funded from the collection account | `charge.success` webhook (channel `dedicated_nuban`) → verified → ledger credit → `SalaryReceivedEvent` → split. No debit of any external account | `salaryArrives_splitRunsOnce_ledgerBalances` |
| CRUD wallets, beneficiaries, split rules (fixed and/or %) | `/wallets`, `/beneficiaries`, `/split-rules` (+ activate/pause/preview) | `scripts/check-api-docs.py` (all 59 endpoints) |
| Split on a pay cycle and on a manual trigger | Pay-in trigger, hourly catch-up on/after salary day, `POST /splits/run-now` | flow tests, smoke test |
| Send money to beneficiaries via the sandbox | Paystack `/transferrecipient` + `/transfer` with deterministic reference | payout tests |
| Move funds to savings via the sandbox | Salary lands in the Paystack balance through the dedicated account. Savings wallets are ring-fenced sub-accounts of that same Paystack-held money in the ledger, so moving to savings never needs a bank transfer (and costs no fees) | dashboard balances in tests |
| Transaction history, balances, receipts/statements | `/transactions` (filters), `/dashboard`, `/transactions/{id}/receipt` (PDF), `/statements` (CSV/PDF) | smoke steps 11–15 |

## Qualities

| Quality | How | Verified by |
|---|---|---|
| Money accurate, nothing lost or created, sensible rounding | Integer kobo, basis points, round down, remainder stays in salary; engine invariant check | `AllocationEngineTest` (10 tests) |
| Reliable auditable record and balances | Double-entry, immutable ledger (DB triggers), balances derived from lines, trial balance endpoint, audit log | ledger tests; `UPDATE journal_lines` refused on Postgres |
| Transfers safe to retry, never pay twice; failures and callbacks handled | Deterministic reference, atomic claim, retries with backoff, webhook + reconciliation, failed/reversed money returned | `failedTransferReturnsMoney_reversalReturnsMoney`, `duplicateWebhook_*` |
| Split never double-runs per cycle | Unique `(user, YYYY-MM)` + row lock | `concurrentRunNow_producesExactlyOneSplit` (8 parallel calls → 1 split) |
| Secure: authorization, secrets, personal data, validated input, audited actions | Env-var secrets only; AES-GCM account numbers; HMAC for NIN/BVN; Bean Validation on every request; rate limiting; audit log | tests + `docs/architecture/system-design.md` |
| Notifications + transactional emails for key events | In-app notifications + email (Resend) for split completed, transfer failed/succeeded, KYC result, new login | notification list in Postman run |
| Documented well enough for another team | Swagger UI, `openapi.json`, [API reference](api/api-reference.md), Postman collection; docs checked against the live API | `scripts/check-api-docs.py` |

## Deliverables

| Deliverable | Where |
|---|---|
| Repo + README | `README.md` |
| Live API URL on a free host | Render + Neon: `docs/setup/deploy-neon-render.md` |
| OpenAPI + Postman/curl | `docs/api/openapi.json`, `docs/api/api-reference.md`, `docs/api/PaySplit.postman_collection.json`, `scripts/smoke-test.sh` |
| 3–5 min demo | Run order in `docs/api/postman-testing.md` |
| Tool-choice writeup | `docs/tool-choice.md` |

## Notes on "real integrations, not mocked"
- **Payments (Paystack test mode):** the Paystack adapter (`paystack/PaystackPaymentProvider.java`) was run against the real Paystack test API from the live deploy. Paystack returned `"Dedicated NUBAN is not available for your business"`: the dedicated-account feature is only enabled for registered businesses Paystack has approved, which was not possible before the deadline. **The live demo therefore runs `PAYMENTS_PROVIDER=sandbox`.** Switching back is one env var (see `error.txt` ERR-018).
- **KYC (Dojah sandbox):** the real Dojah adapter is built (`kyc/provider/DojahVerificationProvider.java`: NIN/BVN lookup plus selfie match) and is switched on with `KYC_PROVIDER=dojah` plus `DOJAH_APP_ID` and `DOJAH_SECRET_KEY`. Dojah's sign-up only accepts a business email address, so sandbox keys could not be obtained in time. **The live deploy therefore runs `KYC_PROVIDER=sandbox`**, the clearly labelled sandbox adapter. Switching to Dojah needs no code change, only the three environment variables and a redeploy (see `error.txt` ERR-016).
- The `sandbox` adapters exist for automated tests, offline development and the case above, and are selected only by environment variable.
- **Authentication** is implemented in the API itself (industry-standard JWT + BCrypt + email verification). Its email step uses a real provider (Resend) when `EMAIL_PROVIDER=resend`.
