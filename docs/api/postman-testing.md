# Testing the API with Postman (or curl)

## Files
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
| 8 | Admin login, then **Admin: simulate salary pay-in** | `200`. The split runs automatically within a second or two |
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
