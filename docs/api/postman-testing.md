# Testing the API with Postman (or curl)

## Files
- **Readable API reference:** [`api-reference.md`](api-reference.md) (every endpoint, fields, rules, examples, errors)
- **Postman collection:** [`PaySplit.postman_collection.json`](PaySplit.postman_collection.json). Import it in Postman with **Import → File**.
- **OpenAPI spec:** [`openapi.json`](openapi.json). Postman can also import this directly. The live version is at `/v3/api-docs`, and Swagger UI is at `/swagger-ui.html`.
- **curl version of the whole journey:** [`scripts/smoke-test.sh`](../../scripts/smoke-test.sh)

## Before you start
1. Run the API with the sandbox profile: `SPRING_PROFILES_ACTIVE=sandbox DB_PASSWORD=paysplit ./mvnw spring-boot:run`.
2. In the collection's **Variables**, set `baseUrl`. Use `http://localhost:8080`, or your Render URL.
3. Set `email` to a new address each time you start from scratch.

## Run order
Run the folders top to bottom. The **Login**, **Create wallet** and **Create beneficiary** requests save the token and ids into variables automatically.

| Step | Request | What to check |
|---|---|---|
| 1 | Register | `201`. A 6-digit code is "emailed". With `EMAIL_PROVIDER=log` it is printed in the app console |
| 2 | Verify email | Put the code into the `emailCode` variable first. Expect `200` |
| 3 | Login | `200`. `token` and `refreshToken` are saved |
| 4 | Update profile, then KYC: verify NIN, then KYC: liveness | Liveness returns `APPROVED`. In sandbox, IDs starting with `0` are "not found" and a selfie containing `nomatch` fails |
| 5 | Salary account | `ACTIVE`, with an account number and bank |
| 6 | Create wallet, Create beneficiary, then the two rules | `201` each |
| 7 | Preview split | Shows exactly what ₦600,000 would do, without moving money |
| 8 | Admin login, then **Admin: test salary pay-in** | `200`. The split runs automatically within a second or two |
| 9 | Run split now | `409 SPLIT_ALREADY_RAN`. This proves there are no double runs |
| 10 | Dashboard, Transactions, Payouts | The money is where the rules said |
| 11 | Statement CSV/PDF, Admin: trial balance | `balanced: true` |

## Things worth showing a reviewer
- **No token:** `GET /api/v1/wallets` without a token returns `401` with code `UNAUTHORIZED`.
- **Someone else's data:** another user's wallet id returns `404`, not `403`, so we don't reveal that it exists.
- **Bad input:** `POST /api/v1/wallets` with `{}` returns `400 VALIDATION_FAILED` with `fieldErrors`.
- **Withdraw twice with the same `Idempotency-Key`:** the money moves only once.
- **Duplicate webhook:** send the same `charge.success` body twice to `/api/v1/webhooks/paystack` (sandbox signature header `x-paystack-signature: sandbox-webhook-secret`). The first returns `PROCESSED`, the second `DUPLICATE`.

## Is the documentation accurate?
`scripts/check-api-docs.py` calls **all 59 documented operations** on a running API and compares each status code and each response field with the live spec. Last run (Dec 6, 2026): 59 of 59 called, every status documented, no undocumented fields. The only differences are null fields left out of responses, which the spec description states.

## Amounts
Every amount is an integer in **kobo**: `60000000` = ₦600,000.00. Percentages are **basis points**: `1000` = 10%.

## Postman run results (Dec 6, 2026, 07:10 WAT)
The collection was run end to end with **Newman** (Postman's command-line runner) against the API on real PostgreSQL with the sandbox profile. Every request has an automatic check on its status code.

**Result: 33 requests, 33 assertions, 0 failures.** Average response time: 39 ms.

To reproduce:
```bash
npx newman run docs/api/PaySplit.postman_collection.json \
  --env-var baseUrl=http://localhost:8080 --env-var email=you@example.com \
  --env-var emailCode=<code from the log> --env-var nin=<11 digits>
```
Register the email first, so you can read the code from the log before the run.

| # | Request | Status | Time | Result |
|---|---|---|---|---|
| 1 | Register | 201 | 34 ms | PASS |
| 2 | Verify email (code from email / log) | 200 | 19 ms | PASS |
| 3 | Login | 200 | 364 ms | PASS |
| 4 | Refresh token | 200 | 16 ms | PASS |
| 5 | Forgot password | 200 | 14 ms | PASS |
| 6 | Admin login | 200 | 364 ms | PASS |
| 7 | My profile | 200 | 9 ms | PASS |
| 8 | Update profile | 200 | 14 ms | PASS |
| 9 | KYC: verify NIN | 200 | 15 ms | PASS |
| 10 | KYC: liveness selfie | 200 | 15 ms | PASS |
| 11 | KYC status | 200 | 8 ms | PASS |
| 12 | Salary account (dedicated virtual account) | 200 | 31 ms | PASS |
| 13 | Create wallet | 201 | 18 ms | PASS |
| 14 | List wallets | 200 | 12 ms | PASS |
| 15 | Banks | 200 | 6 ms | PASS |
| 16 | Create beneficiary | 201 | 15 ms | PASS |
| 17 | Rule: 20% to wallet | 201 | 21 ms | PASS |
| 18 | Rule: fixed to beneficiary | 201 | 17 ms | PASS |
| 19 | Preview split | 200 | 9 ms | PASS |
| 20 | Admin: test salary pay-in (labelled ADMIN_TEST) | 200 | 32 ms | PASS |
| 21 | Run split now | 409 | 11 ms | PASS |
| 22 | Split history | 200 | 10 ms | PASS |
| 23 | Payouts | 200 | 9 ms | PASS |
| 24 | Withdraw wallet to salary | 200 | 27 ms | PASS |
| 25 | Dashboard | 200 | 19 ms | PASS |
| 26 | Transactions | 200 | 14 ms | PASS |
| 27 | Statement CSV | 200 | 11 ms | PASS |
| 28 | Statement PDF | 200 | 84 ms | PASS |
| 29 | Notifications | 200 | 8 ms | PASS |
| 30 | Users | 200 | 26 ms | PASS |
| 31 | Ledger trial balance | 200 | 8 ms | PASS |
| 32 | Run reconciliation | 200 | 27 ms | PASS |
| 33 | Audit log | 200 | 12 ms | PASS |

Request 21 returning **409** is the expected result: the salary was already split automatically when it arrived, so a second split for the same month is refused.
