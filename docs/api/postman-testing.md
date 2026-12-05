## Wallet Management API

### 1. Create Wallet

**Method:** POST  
**Endpoint:** `http://localhost:8080/api/v1/wallets`  
**Authorization:** Basic Auth  
**Username:** `david`  
**Password:** Your configured application password

**Request Body:**

```json
{
  "name": "Travel Fund",
  "currency": "NGN"
}
```

**Expected Result:** `200 OK`

Creates a new wallet and saves it to the MySQL database.

### 2. Retrieve Wallets

**Method:** GET  
**Endpoint:** `http://localhost:8080/api/v1/wallets`  
**Authorization:** Basic Auth

**Expected Result:** `200 OK`

Returns a list of wallets previously created.

### Test Results

| Test                 | Result |
| -------------------- | ------ |
| Create wallet        | PASS   |
| Retrieve wallets     | PASS   |
| MySQL persistence    | PASS   |
| Basic authentication | PASS   |

### Current Limitations

- Wallets are not yet associated with individual users.
- Wallet balances have not yet been implemented.
- Duplicate wallet names are currently allowed.
- Currency validation currently checks for a three-letter uppercase code.
- Financial transaction history and ledger integration are pending.

## Beneficiary Management API

### 1. Create Beneficiary

**Method:** POST  
**Endpoint:** `http://localhost:8080/api/v1/beneficiaries`  
**Authorization:** Basic Auth  
**Username:** david  
**Password:** Your configured application password

**Request Body:**

```json
{
  "name": "Mother",
  "bankName": "GTBank",
  "bankCode": "058",
  "accountNumber": "0123456789",
  "currency": "NGN"
}
```

**Expected Result:** `201 Created`

The response should contain the beneficiary ID, name, bank details, masked account number, currency, active status, and creation timestamp.

### 2. Retrieve Beneficiaries

**Method:** GET  
**Endpoint:** `http://localhost:8080/api/v1/beneficiaries`  
**Authorization:** Basic Auth

**Expected Result:** `200 OK`

Returns an array of registered beneficiaries.

**Security Check:** Account numbers should be masked in the response. The full account number should not be exposed through the API.

### Test Results

| Test                   | Result |
| ---------------------- | ------ |
| Create beneficiary     | PASS   |
| Retrieve beneficiaries | PASS   |
| Database persistence   | PASS   |
| Account number masking | PASS   |
| Basic authentication   | PASS   |

## Split Rule Management API

### 1. Create Percentage Split Rule

**Method:** POST  
**Endpoint:** `http://localhost:8080/api/v1/split-rules`  
**Authorization:** Basic Auth  
**Username:** david

**Request Body:**

```json
{
  "name": "Monthly Savings",
  "type": "PERCENTAGE",
  "amount": 2000,
  "walletId": 1,
  "beneficiaryId": null
}
```

**Expected Result:** `201 Created`

The rule allocates 20% of incoming salary to wallet ID 1. Percentage values use basis points, where 10000 represents 100%.

### Test Results

| Test                             | Result |
| -------------------------------- | ------ |
| Percentage split rule creation   | PASS   |
| Wallet destination validation    | PASS   |
| Nullable beneficiary destination | PASS   |
| Database persistence             | PASS   |

### Known Untested Scenarios

- Fixed allocation creation.
- Beneficiary destination allocation.
- Invalid percentage above 100%.
- Missing destination.
- Both destinations supplied.
- Nonexistent wallet or beneficiary.

## Split Rule Management API

**Date:** 2026-12-05

### API Endpoints

POST /api/v1/split-rules, GET /api/v1/split-rules

### Test Results

Percentage rule creation, wallet destination validation, nullable beneficiary ID, MySQL persistence

## Salary Allocation Engine

### Endpoint

`GET /api/v1/allocations/calculate?salaryAmount=50000000`

### Authentication

HTTP Basic Authentication using the existing development credentials.

### Test Results

| Test                           | Expected Result                  | Observed Result |
| ------------------------------ | -------------------------------- | --------------- |
| Valid salary and split rules   | 200 OK with allocation breakdown | Passed          |
| Percentage allocation          | Correct percentage of salary     | Passed          |
| Fixed allocation               | Configured amount allocated      | Passed          |
| Invalid salary amount          | Rejection                        | Tested          |
| Percentage above 100%          | Rejection during rule creation   | Tested          |
| Combined rules exceed salary   | Allocation rejected              | Passed          |
| Over-allocation error handling | 400 Bad Request                  | Passed          |

### Over-allocation Test

Configured split rules exceeding a salary of ₦500,000.

The allocation engine rejected the calculation.

Initial response: HTTP 500 Internal Server Error.

After updating the controller's exception handling: HTTP 400 Bad Request.

### Money Representation

Salary and allocation amounts are supplied in kobo.

Example:
₦500,000 = 50,000,000 kobo.

Percentage rules use basis points.

Example:
20% = 2000 basis points.

### Result

The allocation endpoint successfully calculates distributions and prevents total allocations from exceeding the salary amount.

### Salary Processing with Idempotency

**Endpoint:** `POST /api/v1/salary/process`

**Purpose:** Processes incoming salary according to the user's configured split rules and prevents duplicate wallet credits when the same request is retried.

**Query Parameter:**

- `salaryAmount` — Salary amount in kobo.

**Required Header:**

- `Idempotency-Key` — A unique identifier for each salary processing request.

**Example Request:**

`POST http://localhost:8080/api/v1/salary/process?salaryAmount=50000000`

Header:
`Idempotency-Key: salary-dec-001`

**Expected Behavior:**

1. First request processes salary and credits eligible wallets.
2. Repeating the same request with the same key does not execute wallet credits again.
3. Reusing the key with a different salary amount returns HTTP 409 Conflict.
4. A new idempotency key represents a new processing request.

**Testing:**

- Send the request twice with the same key.
- Check wallet balance before and after the retry.
- Confirm that the second request does not increase the balance again.

**Limitation:**
Sequential retries are protected. Concurrent duplicate requests still require additional handling.

## Salary Webhook Simulation

### Endpoint

POST `/api/v1/webhooks/salary`

### Purpose

Simulates an incoming salary notification from a payment provider and triggers PaySplit's salary allocation engine.

### Request Body

```json
{
  "eventId": "salary-event-001",
  "accountReference": "user-account-001",
  "amount": 50000000
}
```

## Payout Management

### Create Payout

POST `/api/v1/payouts?beneficiaryId=1&amount=5000000`

Creates a payout record for a beneficiary.

### Get All Payouts

GET `/api/v1/payouts`

Returns all recorded payouts.

### Get Beneficiary Payouts

GET `/api/v1/payouts/beneficiary/1`

Returns payout history for a specific beneficiary.

### Complete Payout

PATCH `/api/v1/payouts/1/complete`

Updates the payout status to COMPLETED.

### Testing Results

- Payout creation: 200 OK
- Payout listing: 200 OK
- Beneficiary payout history: 200 OK
- Payout completion endpoint implemented

### Limitation

Payouts are simulated records. COMPLETED status does not represent a real bank transfer.

## Salary Webhook & Duplicate Event Protection

### Endpoint

`POST /api/v1/webhooks/salary`

### Purpose

Simulates an incoming salary payment webhook and triggers automatic salary allocation.

The system uses a persistent event ID to prevent the same salary event from being processed more than once.

### Request Body

```json
{
  "eventId": "salary-event-001",
  "accountReference": "user-account-001",
  "amount": 50000000
}
```

Amount is represented in minor currency units (kobo). `50000000` represents ₦500,000.

### Test 1: Process a New Salary Event

Send the request with a new event ID.

Expected:

- HTTP 200 OK
- Salary allocation calculated
- Wallet allocations credited
- Beneficiary allocations create payout records
- Event recorded as completed

### Test 2: Retry the Same Event

Send the exact same request again.

Expected:

- HTTP 200 OK
- Existing event recognized
- No additional wallet credit or payout creation

### Test 3: Reuse Event ID With a Different Amount

Keep the event ID but change the amount.

Expected:

- Request rejected
- No additional salary processing
- Current implementation returns HTTP 500 for this conflict; proper HTTP 409 handling remains a planned improvement

### Implementation Notes

- Salary events are stored persistently in the database.
- Event IDs have a unique database constraint.
- Webhook processing also uses the existing salary idempotency record.
- This is a simulated webhook integration, not a verified real bank webhook.
- Provider signature verification and robust concurrent duplicate handling remain future improvements.

## KYC Verification

### Submit KYC

**POST** `/api/v1/kyc/submit?userId=1`

Request Body:

```json
{
  "nin": "12345678901",
  "bvn": "12345678901"
}
```

Expected:

- HTTP 200 OK
- KYC record created
- Status returned as VERIFIED

Note: This is a simulated verification flow. No external NIN or BVN provider is connected.

### Check KYC Status

**GET** `/api/v1/kyc/status?userId=1`

Expected:

- HTTP 200 OK
- Returns user ID, KYC status, submission time, and verification time.

## Payout KYC Restriction

### Create Payout

**POST** `/api/v1/payouts?beneficiaryId=1&amount=5000000`

Expected:

- Payout creation allowed after KYC verification.
- Unverified users are blocked from initiating payouts.

### Implementation Notes

- KYC records are stored persistently.
- NIN and BVN format validation requires 11 digits.
- Payout service checks KYC status before creating a payout.
- Current implementation uses a simulated verification process and a temporary user ID assumption.
- Real identity provider integration and authenticated user ownership remain future improvements.

## Scheduled Salary API

### Schedule a Salary

**POST** `/api/v1/scheduled-salaries`

Request body:

```json
{
  "salaryAmount": 50000000,
  "executionTime": "2026-12-05T16:30:00"
}
```

Expected behavior:

- Accepts valid future execution times.
- Rejects past execution times.
- Persists the scheduled salary with a unique idempotency key.

### Retrieve All Schedules

**GET** `/api/v1/scheduled-salaries`

Expected behavior:

- Returns scheduled salary records, including pending, completed, and failed jobs.

### Retrieve Pending Schedules

**GET** `/api/v1/scheduled-salaries/pending`

Expected behavior:

- Returns only salary schedules with status `SCHEDULED`.

### Automatic Execution

The scheduler checks for due salary jobs every 60 seconds.

Due jobs are processed through the existing salary processing service and their statuses are updated accordingly.

## Reconciliation API Testing

### Base URL

`http://localhost:8080`

### 1. Reconcile Transactions

**Method:** POST

**Endpoint:**

`/api/v1/reconciliation`

**Headers:**

`Content-Type: application/json`

**Body:**

```json
[
  {
    "reference": "a3af141c-6008-467c-aeb1-222274f4465e",
    "amount": 50000000,
    "currency": "NGN"
  },
  {
    "reference": "SALARY-002",
    "amount": 25000000,
    "currency": "NGN"
  },
  {
    "reference": "UNKNOWN-001",
    "amount": 10000000,
    "currency": "NGN"
  },
  {
    "reference": "a3af141c-6008-467c-aeb1-222274f4465e",
    "amount": 50000000,
    "currency": "NGN"
  }
]
```

**Expected result:**

- One matched transaction.
- Two missing internal transactions.
- One duplicate external transaction.
- No amount mismatch.
- No currency mismatch.

Expected summary:

```json
{
  "totalExternalTransactions": 4,
  "matched": 1,
  "amountMismatches": 0,
  "currencyMismatches": 0,
  "missingInternalTransactions": 2,
  "duplicateExternalTransactions": 1
}
```

The response also contains the detailed reconciliation records.

### 2. Retrieve Reconciliation History

**Method:** GET

**Endpoint:**

`/api/v1/reconciliation`

**Expected result:**

Returns previously persisted reconciliation records, including their status, external and internal references, amounts, currencies, and reconciliation timestamps.

### 3. Filter by Reconciliation Status

**Method:** GET

**Endpoint:**

`/api/v1/reconciliation/status/MATCHED`

Other supported statuses:

- `AMOUNT_MISMATCH`
- `CURRENCY_MISMATCH`
- `MISSING_INTERNAL`
- `DUPLICATE_EXTERNAL`

**Expected result:**

Returns reconciliation records matching the requested status.

### 4. Amount Mismatch Test

Submit an existing internal transaction reference with a different external amount.

Example:

```json
[
  {
    "reference": "a3af141c-6008-467c-aeb1-222274f4465e",
    "amount": 40000000,
    "currency": "NGN"
  }
]
```

Expected status:

`AMOUNT_MISMATCH`

### 5. Currency Mismatch Test

Submit an existing internal transaction reference and amount with a different currency.

Example:

```json
[
  {
    "reference": "a3af141c-6008-467c-aeb1-222274f4465e",
    "amount": 50000000,
    "currency": "USD"
  }
]
```

Expected status:

`CURRENCY_MISMATCH`

### 6. Missing Internal Transaction Test

Submit an external transaction with a reference that does not exist internally.

Expected status:

`MISSING_INTERNAL`

### 7. Duplicate External Transaction Test

Submit the same external reference twice within one batch.

Expected:

- First occurrence is reconciled normally.
- Subsequent occurrence is classified as `DUPLICATE_EXTERNAL`.

### 8. Validation Tests

Test the following invalid requests:

- Empty request body.
- Empty transaction reference.
- Missing amount.
- Zero amount.
- Negative amount.
- Missing currency.

Expected: Request validation rejects invalid transaction input.

### Testing Notes

Reconciliation is currently tested using locally supplied external transaction records. Real payment-provider transaction feeds are not yet integrated.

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
