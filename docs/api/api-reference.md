# PaySplit API reference

_Generated from the OpenAPI spec by `scripts/gen-api-reference.py`. Do not edit by hand: change the code, then regenerate._

## Basics

- **Base URL:** `https://<your-render-service>.onrender.com` (local: `http://localhost:8080`). All paths start with `/api/v1`.
- **Auth:** call `POST /api/v1/auth/login` and send `Authorization: Bearer <accessToken>` on every other call. Access tokens last 15 minutes; get a new one with `POST /api/v1/auth/refresh`.
- **Money:** every amount is an integer in **kobo** (`60000000` = ₦600,000.00). Percentages are **basis points** (`1000` = 10%).
- **Null fields** are left out of responses.
- **Ownership:** you only ever see your own data. Someone else's id returns `404`.
- **Idempotency:** `POST /wallets/{id}/withdraw` needs an `Idempotency-Key` header (any unique string, e.g. a UUID). Sending the same key again never moves money twice.
- **Rate limits:** auth endpoints 10 requests/minute per IP, sensitive endpoints 30/minute → `429 RATE_LIMITED`.
- **Interactive docs:** `/swagger-ui.html`. **Machine-readable spec:** `/v3/api-docs` or [`openapi.json`](openapi.json).

## Errors

Every error has the same shape:

```json
{
  "timestamp": "2026-12-06T07:00:00Z",
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "Some fields are invalid",
  "path": "/api/v1/wallets",
  "fieldErrors": {
    "name": "must not be blank"
  }
}
```

| Status | Meaning | Example codes |
|---|---|---|
| 400 | Invalid input | `VALIDATION_FAILED`, `BAD_REQUEST`, `INVALID_RANGE` |
| 401 | Not logged in, or token expired | `UNAUTHORIZED`, `INVALID_CREDENTIALS` |
| 403 | Not allowed | `FORBIDDEN`, `EMAIL_NOT_VERIFIED` |
| 404 | Not found (or not yours) | `NOT_FOUND` |
| 409 | Conflicts with current state | `SPLIT_ALREADY_RAN`, `LEDGER_REFERENCE_CONFLICT`, `KYC_ID_IN_USE` |
| 422 | Business rule refused | `KYC_REQUIRED`, `INSUFFICIENT_FUNDS`, `OVER_ALLOCATED`, `NO_ACTIVE_RULES` |
| 429 | Too many requests | `RATE_LIMITED` |

## Endpoints

| Area | Endpoints |
|---|---|
| [Auth](#auth) | 8 |
| [Profile](#profile) | 3 |
| [KYC](#kyc) | 3 |
| [Salary account](#salary-account) | 2 |
| [Wallets](#wallets) | 6 |
| [Beneficiaries](#beneficiaries) | 6 |
| [Split rules](#split-rules) | 8 |
| [Splits](#splits) | 3 |
| [Payouts](#payouts) | 2 |
| [Dashboard](#dashboard) | 1 |
| [History](#history) | 4 |
| [Notifications](#notifications) | 3 |
| [Webhooks](#webhooks) | 1 |
| [Admin](#admin) | 9 |

### Auth

Sign up, email verification, sign in, token refresh, password reset. Rate limited per IP.

#### `POST /api/v1/auth/forgot-password`

Email a password reset code

**Auth:** none (public)

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `email` | string | yes | min length `1` |

```json
{
  "email": "ada@example.com"
}
```

**Response `200`:** MessageResponse

| Field | Type |
|---|---|
| `message` | string |

**Errors:** `400`, `429`

#### `POST /api/v1/auth/login`

Sign in; returns a 15-minute access token and a refresh token

**Auth:** none (public)

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `email` | string | yes | min length `1` |
| `password` | string | yes | min length `1` |

```json
{
  "email": "ada@example.com",
  "password": "Str0ng!Pass"
}
```

**Response `200`:** TokenResponse

| Field | Type |
|---|---|
| `tokenType` | string |
| `accessToken` | string |
| `expiresIn` | integer (int64) |
| `refreshToken` | string |
| `emailVerified` | boolean |

**Errors:** `400`, `429`

#### `POST /api/v1/auth/logout`

Revoke a refresh token

**Auth:** none (public)

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `refreshToken` | string | yes | min length `1` |

```json
{
  "refreshToken": "<refresh token>"
}
```

**Response `204`:** No Content

**Errors:** `400`, `429`

#### `POST /api/v1/auth/refresh`

Exchange a refresh token for new tokens (refresh tokens are single-use)

**Auth:** none (public)

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `refreshToken` | string | yes | min length `1` |

```json
{
  "refreshToken": "<refresh token>"
}
```

**Response `200`:** TokenResponse

| Field | Type |
|---|---|
| `tokenType` | string |
| `accessToken` | string |
| `expiresIn` | integer (int64) |
| `refreshToken` | string |
| `emailVerified` | boolean |

**Errors:** `400`, `429`

#### `POST /api/v1/auth/register`

Create an account; a 6-digit verification code is emailed

**Auth:** none (public)

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `firstName` | string | yes | max length `100` |
| `lastName` | string | yes | max length `100` |
| `email` | string | yes | max length `254` |
| `password` | string | yes | min length `1`, pattern `^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).{8,72}$` |
| `confirmPassword` | string | yes | min length `1` |

```json
{
  "firstName": "Ada",
  "lastName": "Obi",
  "email": "ada@example.com",
  "password": "Str0ng!Pass",
  "confirmPassword": "Str0ng!Pass"
}
```

**Response `201`:** RegisterResponse

| Field | Type |
|---|---|
| `userId` | integer (int64) |
| `email` | string |
| `message` | string |

**Errors:** `400`, `429`

#### `POST /api/v1/auth/resend-verification`

Send a new verification code (max one per minute)

**Auth:** none (public)

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `email` | string | yes | min length `1` |

```json
{
  "email": "ada@example.com"
}
```

**Response `200`:** MessageResponse

| Field | Type |
|---|---|
| `message` | string |

**Errors:** `400`, `429`

#### `POST /api/v1/auth/reset-password`

Set a new password with the emailed code; signs out all sessions

**Auth:** none (public)

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `email` | string | yes | min length `1` |
| `code` | string | yes | min length `1`, pattern `\d{6}` |
| `newPassword` | string | yes | min length `1`, pattern `^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).{8,72}$` |

```json
{
  "email": "ada@example.com",
  "code": "123456",
  "newPassword": "N3w!Passw0rd"
}
```

**Response `200`:** MessageResponse

| Field | Type |
|---|---|
| `message` | string |

**Errors:** `400`, `429`

#### `POST /api/v1/auth/verify-email`

Verify email with the emailed code

**Auth:** none (public)

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `email` | string | yes | min length `1` |
| `code` | string | yes | min length `1`, pattern `\d{6}` |

```json
{
  "email": "ada@example.com",
  "code": "123456"
}
```

**Response `200`:** MessageResponse

| Field | Type |
|---|---|
| `message` | string |

**Errors:** `400`, `429`

### Profile

My profile, country/phone setup, expected salary date, data export

#### `GET /api/v1/me`

My profile

**Auth:** bearer token

**Response `200`:** ProfileView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `email` | string |
| `firstName` | string |
| `lastName` | string |
| `role` | string |
| `emailVerified` | boolean |
| `country` | string |
| `phone` | string |
| `salaryDay` | integer |
| `expectedSalaryAmount` | integer (int64) |
| `timezone` | string |
| `currency` | string |
| `createdAt` | string (date-time) |
| `profileComplete` | boolean |

**Errors:** `401`

#### `PATCH /api/v1/me`

Update profile: country + phone (required before KYC), salary day (1-31), expected salary (kobo)

**Auth:** bearer token

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `firstName` | string | no | min length `1`, max length `100` |
| `lastName` | string | no | min length `1`, max length `100` |
| `country` | string | no | pattern `^[A-Z]{2}$` |
| `phone` | string | no | pattern `^\+?\d{10,15}$` |
| `salaryDay` | integer | no | min `1`, max `31` |
| `expectedSalaryAmount` | integer (int64) | no | max `100000000000`, > `0` |
| `timezone` | string | no | max length `50` |

```json
{
  "country": "NG",
  "phone": "08012345678",
  "salaryDay": 25,
  "expectedSalaryAmount": 60000000
}
```

**Response `200`:** ProfileView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `email` | string |
| `firstName` | string |
| `lastName` | string |
| `role` | string |
| `emailVerified` | boolean |
| `country` | string |
| `phone` | string |
| `salaryDay` | integer |
| `expectedSalaryAmount` | integer (int64) |
| `timezone` | string |
| `currency` | string |
| `createdAt` | string (date-time) |
| `profileComplete` | boolean |

**Errors:** `400`, `401`, `409`, `422`

#### `GET /api/v1/me/export`

Download all my data (privacy: data portability)

**Auth:** bearer token

**Response `200`:** DataExport

| Field | Type |
|---|---|
| `exportedAt` | string (date-time) |
| `profile` | ProfileView |
| `kycStatus` | string |
| `transactions` | array of TransactionView |

**Errors:** `401`

### KYC

Identity verification (BVN or NIN) plus selfie liveness. Gates all money movement.

#### `GET /api/v1/kyc`

My verification status and next step

**Auth:** bearer token

**Response `200`:** KycView

| Field | Type |
|---|---|
| `status` | enum: NOT_STARTED, IN_PROGRESS, PENDING_REVIEW, ACTION_REQUIRED, APPROVED, REJECTED |
| `country` | string |
| `idType` | enum: BVN, NIN |
| `maskedId` | string |
| `provider` | string |
| `identityVerifiedAt` | string (date-time) |
| `livenessVerifiedAt` | string (date-time) |
| `approvedAt` | string (date-time) |
| `message` | string |
| `nextStep` | string |
| `canMoveMoney` | boolean |

**Errors:** `401`

#### `POST /api/v1/kyc/identity`

Step 1: verify a BVN or NIN with the provider (Nigeria: Dojah)

**Auth:** bearer token

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `idType` | enum: BVN, NIN | yes |  |
| `idNumber` | string | yes | min length `1`, pattern `\d{11}` |

```json
{
  "idType": "NIN",
  "idNumber": "70123456789"
}
```

**Response `200`:** KycView

| Field | Type |
|---|---|
| `status` | enum: NOT_STARTED, IN_PROGRESS, PENDING_REVIEW, ACTION_REQUIRED, APPROVED, REJECTED |
| `country` | string |
| `idType` | enum: BVN, NIN |
| `maskedId` | string |
| `provider` | string |
| `identityVerifiedAt` | string (date-time) |
| `livenessVerifiedAt` | string (date-time) |
| `approvedAt` | string (date-time) |
| `message` | string |
| `nextStep` | string |
| `canMoveMoney` | boolean |

**Errors:** `400`, `401`, `409`, `422`

#### `POST /api/v1/kyc/liveness`

Step 2: selfie liveness and face match against the ID photo

**Auth:** bearer token

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `idNumber` | string | yes | min length `1`, pattern `\d{11}` |
| `selfieImage` | string | yes | max length `4000000` |

```json
{
  "idNumber": "70123456789",
  "selfieImage": "<base64 JPEG selfie>"
}
```

**Response `200`:** KycView

| Field | Type |
|---|---|
| `status` | enum: NOT_STARTED, IN_PROGRESS, PENDING_REVIEW, ACTION_REQUIRED, APPROVED, REJECTED |
| `country` | string |
| `idType` | enum: BVN, NIN |
| `maskedId` | string |
| `provider` | string |
| `identityVerifiedAt` | string (date-time) |
| `livenessVerifiedAt` | string (date-time) |
| `approvedAt` | string (date-time) |
| `message` | string |
| `nextStep` | string |
| `canMoveMoney` | boolean |

**Errors:** `400`, `401`, `409`, `422`

### Salary account

Dedicated virtual account that receives salary (provisioned after KYC)

#### `GET /api/v1/salary-account`

My salary account details, balance and next expected salary date

**Auth:** bearer token

**Response `200`:** SalaryAccountView

| Field | Type |
|---|---|
| `status` | string |
| `bankName` | string |
| `accountNumber` | string |
| `accountName` | string |
| `message` | string |
| `balance` | integer (int64) |
| `currency` | string |
| `salaryDay` | integer |
| `nextExpectedSalaryDate` | string (date) |

**Errors:** `401`

#### `POST /api/v1/salary-account/provision`

Retry provisioning (KYC required). Normally automatic after KYC approval.

**Auth:** bearer token

**Response `200`:** SalaryAccountView

| Field | Type |
|---|---|
| `status` | string |
| `bankName` | string |
| `accountNumber` | string |
| `accountName` | string |
| `message` | string |
| `balance` | integer (int64) |
| `currency` | string |
| `salaryDay` | integer |
| `nextExpectedSalaryDate` | string (date) |

**Errors:** `401`, `409`, `422`

### Wallets

Purpose-based savings wallets. Balances are derived from the ledger.

#### `GET /api/v1/wallets`

List my wallets with balances and target progress

**Auth:** bearer token

**Response `200`:** array of WalletView

**Errors:** `401`

#### `POST /api/v1/wallets`

Create a wallet (allowed before KYC)

**Auth:** bearer token

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `name` | string | yes | max length `100` |
| `category` | enum: SAVINGS, EMERGENCY, RENT, EDUCATION, BILLS, TRAVEL, INVESTMENT, OTHER | yes |  |
| `targetAmount` | integer (int64) | no | max `100000000000`, > `0` |

```json
{
  "name": "Savings",
  "category": "SAVINGS",
  "targetAmount": 240000000
}
```

**Response `201`:** WalletView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `name` | string |
| `category` | enum: SAVINGS, EMERGENCY, RENT, EDUCATION, BILLS, TRAVEL, INVESTMENT, OTHER |
| `currency` | string |
| `balance` | integer (int64) |
| `targetAmount` | integer (int64) |
| `progressBasisPoints` | integer |
| `splitRuleId` | integer (int64) |
| `createdAt` | string (date-time) |

**Errors:** `400`, `401`, `409`, `422`

#### `DELETE /api/v1/wallets/{id}`

Delete an empty wallet that has no split rule

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Response `204`:** No Content

**Errors:** `400`, `401`, `404`, `409`, `422`

#### `GET /api/v1/wallets/{id}`

Wallet detail

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Response `200`:** WalletView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `name` | string |
| `category` | enum: SAVINGS, EMERGENCY, RENT, EDUCATION, BILLS, TRAVEL, INVESTMENT, OTHER |
| `currency` | string |
| `balance` | integer (int64) |
| `targetAmount` | integer (int64) |
| `progressBasisPoints` | integer |
| `splitRuleId` | integer (int64) |
| `createdAt` | string (date-time) |

**Errors:** `400`, `401`, `404`

#### `PATCH /api/v1/wallets/{id}`

Rename, change category or target

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `name` | string | no | min length `1`, max length `100` |
| `category` | enum: SAVINGS, EMERGENCY, RENT, EDUCATION, BILLS, TRAVEL, INVESTMENT, OTHER | no |  |
| `targetAmount` | integer (int64) | no | max `100000000000`, > `0` |
| `clearTarget` | boolean | no |  |

```json
{
  "name": "House savings"
}
```

**Response `200`:** WalletView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `name` | string |
| `category` | enum: SAVINGS, EMERGENCY, RENT, EDUCATION, BILLS, TRAVEL, INVESTMENT, OTHER |
| `currency` | string |
| `balance` | integer (int64) |
| `targetAmount` | integer (int64) |
| `progressBasisPoints` | integer |
| `splitRuleId` | integer (int64) |
| `createdAt` | string (date-time) |

**Errors:** `400`, `401`, `404`, `409`, `422`

#### `POST /api/v1/wallets/{id}/withdraw`

Move money from this wallet back to the salary account (KYC required, idempotent)

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |
| `Idempotency-Key` | header | string | yes |

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `amount` | integer (int64) | yes | max `100000000000`, > `0` |

```json
{
  "amount": 100000
}
```

**Response `200`:** WalletView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `name` | string |
| `category` | enum: SAVINGS, EMERGENCY, RENT, EDUCATION, BILLS, TRAVEL, INVESTMENT, OTHER |
| `currency` | string |
| `balance` | integer (int64) |
| `targetAmount` | integer (int64) |
| `progressBasisPoints` | integer |
| `splitRuleId` | integer (int64) |
| `createdAt` | string (date-time) |

**Errors:** `400`, `401`, `404`, `409`, `422`

### Beneficiaries

People or businesses that receive transfers. Account numbers are masked.

#### `GET /api/v1/beneficiaries`

List my beneficiaries

**Auth:** bearer token

**Response `200`:** array of BeneficiaryView

**Errors:** `401`

#### `POST /api/v1/beneficiaries`

Add a beneficiary; the account is validated with the payment provider

**Auth:** bearer token

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `name` | string | yes | max length `100` |
| `category` | enum: FAMILY, FRIEND, RENT, BILLS, BUSINESS, CHARITY, OTHER | yes |  |
| `bankName` | string | yes | max length `100` |
| `bankCode` | string | yes | min length `1`, pattern `^\d{3,6}$` |
| `accountNumber` | string | yes | min length `1`, pattern `^\d{10}$` |

```json
{
  "name": "Mum",
  "category": "FAMILY",
  "bankName": "Zenith Bank",
  "bankCode": "057",
  "accountNumber": "0123456789"
}
```

**Response `201`:** BeneficiaryView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `name` | string |
| `category` | enum: FAMILY, FRIEND, RENT, BILLS, BUSINESS, CHARITY, OTHER |
| `bankName` | string |
| `bankCode` | string |
| `maskedAccountNumber` | string |
| `accountName` | string |
| `currency` | string |
| `splitRuleId` | integer (int64) |
| `createdAt` | string (date-time) |

**Errors:** `400`, `401`, `409`, `422`

#### `GET /api/v1/beneficiaries/banks`

Supported banks and their codes

**Auth:** bearer token

**Response `200`:** array of Bank

**Errors:** `401`

#### `DELETE /api/v1/beneficiaries/{id}`

Remove a beneficiary that has no split rule

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Response `204`:** No Content

**Errors:** `400`, `401`, `404`, `409`, `422`

#### `GET /api/v1/beneficiaries/{id}`

Beneficiary detail

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Response `200`:** BeneficiaryView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `name` | string |
| `category` | enum: FAMILY, FRIEND, RENT, BILLS, BUSINESS, CHARITY, OTHER |
| `bankName` | string |
| `bankCode` | string |
| `maskedAccountNumber` | string |
| `accountName` | string |
| `currency` | string |
| `splitRuleId` | integer (int64) |
| `createdAt` | string (date-time) |

**Errors:** `400`, `401`, `404`

#### `PATCH /api/v1/beneficiaries/{id}`

Rename or recategorise (bank details are immutable)

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `name` | string | no | min length `1`, max length `100` |
| `category` | enum: FAMILY, FRIEND, RENT, BILLS, BUSINESS, CHARITY, OTHER | no |  |

```json
{
  "name": "Mummy"
}
```

**Response `200`:** BeneficiaryView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `name` | string |
| `category` | enum: FAMILY, FRIEND, RENT, BILLS, BUSINESS, CHARITY, OTHER |
| `bankName` | string |
| `bankCode` | string |
| `maskedAccountNumber` | string |
| `accountName` | string |
| `currency` | string |
| `splitRuleId` | integer (int64) |
| `createdAt` | string (date-time) |

**Errors:** `400`, `401`, `404`, `409`, `422`

### Split rules

Fixed (kobo) or percentage (basis points) rules, one per destination, run in priority order

#### `GET /api/v1/split-rules`

List my rules in execution order

**Auth:** bearer token

**Response `200`:** array of SplitRuleView

**Errors:** `401`

#### `POST /api/v1/split-rules`

Create a rule (DRAFT by default; activate=true requires KYC)

**Auth:** bearer token

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `name` | string | yes | max length `100` |
| `type` | enum: FIXED, PERCENTAGE | yes |  |
| `amount` | integer (int64) | yes | max `100000000000`, > `0` |
| `walletId` | integer (int64) | no | > `0` |
| `beneficiaryId` | integer (int64) | no | > `0` |
| `priority` | integer | yes | min `1`, max `1000` |
| `activate` | boolean | no |  |

```json
{
  "name": "Tithe",
  "type": "PERCENTAGE",
  "amount": 1000,
  "walletId": 1,
  "priority": 1,
  "activate": true
}
```

**Response `201`:** SplitRuleView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `name` | string |
| `type` | enum: FIXED, PERCENTAGE |
| `amount` | integer (int64) |
| `destinationType` | string |
| `destinationId` | integer (int64) |
| `destinationName` | string |
| `priority` | integer |
| `status` | enum: DRAFT, ACTIVE, PAUSED |
| `createdAt` | string (date-time) |
| `updatedAt` | string (date-time) |

**Errors:** `400`, `401`, `409`, `422`

#### `GET /api/v1/split-rules/preview`

Dry run: how a salary of `amount` kobo would be split. Moves no money.

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `amount` | query | integer (int64) | yes |
| `includeDrafts` | query | boolean | no |

**Response `200`:** AllocationResult

| Field | Type |
|---|---|
| `salaryAmount` | integer (int64) |
| `availableAmount` | integer (int64) |
| `totalAllocated` | integer (int64) |
| `remainingAmount` | integer (int64) |
| `partial` | boolean |
| `allocations` | array of AllocationItem |

**Errors:** `400`, `401`

#### `DELETE /api/v1/split-rules/{id}`

Delete a rule

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Response `204`:** No Content

**Errors:** `400`, `401`, `404`, `409`, `422`

#### `GET /api/v1/split-rules/{id}`

Rule detail

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Response `200`:** SplitRuleView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `name` | string |
| `type` | enum: FIXED, PERCENTAGE |
| `amount` | integer (int64) |
| `destinationType` | string |
| `destinationId` | integer (int64) |
| `destinationName` | string |
| `priority` | integer |
| `status` | enum: DRAFT, ACTIVE, PAUSED |
| `createdAt` | string (date-time) |
| `updatedAt` | string (date-time) |

**Errors:** `400`, `401`, `404`

#### `PATCH /api/v1/split-rules/{id}`

Reconfigure a rule (name, type, amount, priority)

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `name` | string | no | min length `1`, max length `100` |
| `type` | enum: FIXED, PERCENTAGE | no |  |
| `amount` | integer (int64) | no | max `100000000000`, > `0` |
| `priority` | integer | no | min `1`, max `1000` |

```json
{
  "name": "Tithe",
  "amount": 1500,
  "priority": 2
}
```

**Response `200`:** SplitRuleView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `name` | string |
| `type` | enum: FIXED, PERCENTAGE |
| `amount` | integer (int64) |
| `destinationType` | string |
| `destinationId` | integer (int64) |
| `destinationName` | string |
| `priority` | integer |
| `status` | enum: DRAFT, ACTIVE, PAUSED |
| `createdAt` | string (date-time) |
| `updatedAt` | string (date-time) |

**Errors:** `400`, `401`, `404`, `409`, `422`

#### `POST /api/v1/split-rules/{id}/activate`

Activate a rule (KYC required; rejects over-allocation)

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Response `200`:** SplitRuleView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `name` | string |
| `type` | enum: FIXED, PERCENTAGE |
| `amount` | integer (int64) |
| `destinationType` | string |
| `destinationId` | integer (int64) |
| `destinationName` | string |
| `priority` | integer |
| `status` | enum: DRAFT, ACTIVE, PAUSED |
| `createdAt` | string (date-time) |
| `updatedAt` | string (date-time) |

**Errors:** `400`, `401`, `404`, `409`, `422`

#### `POST /api/v1/split-rules/{id}/pause`

Pause a rule

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Response `200`:** SplitRuleView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `name` | string |
| `type` | enum: FIXED, PERCENTAGE |
| `amount` | integer (int64) |
| `destinationType` | string |
| `destinationId` | integer (int64) |
| `destinationName` | string |
| `priority` | integer |
| `status` | enum: DRAFT, ACTIVE, PAUSED |
| `createdAt` | string (date-time) |
| `updatedAt` | string (date-time) |

**Errors:** `400`, `401`, `404`, `409`, `422`

### Splits

Split executions. Each pay cycle (month) is split at most once.

#### `GET /api/v1/splits`

My split history, newest first

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `page` | query | integer | no |
| `size` | query | integer | no |

**Response `200`:** PageResponseSplitRunView

| Field | Type |
|---|---|
| `items` | array of SplitRunView |
| `page` | integer |
| `size` | integer |
| `totalItems` | integer (int64) |
| `totalPages` | integer |

**Errors:** `400`, `401`

#### `POST /api/v1/splits/run-now`

Run my split for this month now (409 SPLIT_ALREADY_RAN if this month was already split)

**Auth:** bearer token

**Response `200`:** SplitRunView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `cycleKey` | string |
| `trigger` | enum: PAYIN, SCHEDULED, MANUAL |
| `status` | enum: COMPLETED, PARTIAL |
| `currency` | string |
| `incomeAmount` | integer (int64) |
| `availableAmount` | integer (int64) |
| `allocatedAmount` | integer (int64) |
| `remainderAmount` | integer (int64) |
| `createdAt` | string (date-time) |
| `completedAt` | string (date-time) |
| `items` | array of SplitRunItemView |

**Errors:** `401`, `409`, `422`

#### `GET /api/v1/splits/{id}`

One split run with every rule's outcome

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Response `200`:** SplitRunView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `cycleKey` | string |
| `trigger` | enum: PAYIN, SCHEDULED, MANUAL |
| `status` | enum: COMPLETED, PARTIAL |
| `currency` | string |
| `incomeAmount` | integer (int64) |
| `availableAmount` | integer (int64) |
| `allocatedAmount` | integer (int64) |
| `remainderAmount` | integer (int64) |
| `createdAt` | string (date-time) |
| `completedAt` | string (date-time) |
| `items` | array of SplitRunItemView |

**Errors:** `400`, `401`, `404`

### Payouts

Beneficiary transfers and their live status (read-only: payouts are created by splits)

#### `GET /api/v1/payouts`

My recent payouts

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `page` | query | integer | no |
| `size` | query | integer | no |

**Response `200`:** array of PayoutView

**Errors:** `400`, `401`

#### `GET /api/v1/payouts/{id}`

Payout detail

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Response `200`:** PayoutView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `splitRunId` | integer (int64) |
| `beneficiaryId` | integer (int64) |
| `amount` | integer (int64) |
| `currency` | string |
| `reference` | string |
| `status` | enum: PENDING, PROCESSING, RETRYING, SUCCESS, FAILED, REVERSED |
| `attempts` | integer |
| `nextAttemptAt` | string (date-time) |
| `lastError` | string |
| `createdAt` | string (date-time) |
| `updatedAt` | string (date-time) |

**Errors:** `400`, `401`, `404`

### Dashboard

Everything the home screen needs in one call

#### `GET /api/v1/dashboard`

Balances, verification status, next split, recent activity

**Auth:** bearer token

**Response `200`:** Dashboard

| Field | Type |
|---|---|
| `firstName` | string |
| `currency` | string |
| `verificationStatus` | enum: NOT_STARTED, IN_PROGRESS, PENDING_REVIEW, ACTION_REQUIRED, APPROVED, REJECTED |
| `tier` | string |
| `onboardingSteps` | array of string |
| `salaryAccountStatus` | string |
| `salaryBalance` | integer (int64) |
| `walletsBalance` | integer (int64) |
| `wallets` | array of WalletSummary |
| `salaryReceivedThisCycle` | integer (int64) |
| `currentCycle` | string |
| `splitDoneThisCycle` | boolean |
| `nextExpectedSalaryDate` | string (date) |
| `activeRules` | integer (int64) |
| `lastSplit` | SplitRunView |
| `recentActivity` | array of TransactionView |
| `unreadNotifications` | integer (int64) |

**Errors:** `401`

### History

Transaction history with filters, receipts and CSV/PDF statements

#### `GET /api/v1/statements`

Download a statement for a date range as CSV or PDF (format=csv|pdf)

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `from` | query | string (date) | yes |
| `to` | query | string (date) | yes |
| `format` | query | string | no |

**Response `200`:** string

**Errors:** `400`, `401`

#### `GET /api/v1/transactions`

Paginated, filterable history (type, status, direction, date range, text search)

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `type` | query | enum: SALARY_RECEIVED, WALLET_ALLOCATION, BENEFICIARY_TRANSFER, WALLET_WITHDRAWAL | no |
| `status` | query | enum: PENDING, SUCCESS, FAILED, RETRYING, REVERSED | no |
| `direction` | query | enum: IN, INTERNAL, OUT | no |
| `from` | query | string (date) | no |
| `to` | query | string (date) | no |
| `q` | query | string | no |
| `page` | query | integer | no |
| `size` | query | integer | no |

**Response `200`:** PageResponseTransactionView

| Field | Type |
|---|---|
| `items` | array of TransactionView |
| `page` | integer |
| `size` | integer |
| `totalItems` | integer (int64) |
| `totalPages` | integer |

**Errors:** `400`, `401`

#### `GET /api/v1/transactions/{id}`

Transaction detail

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Response `200`:** TransactionView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `type` | enum: SALARY_RECEIVED, WALLET_ALLOCATION, BENEFICIARY_TRANSFER, WALLET_WITHDRAWAL |
| `direction` | enum: IN, INTERNAL, OUT |
| `amount` | integer (int64) |
| `currency` | string |
| `status` | enum: PENDING, SUCCESS, FAILED, RETRYING, REVERSED |
| `reference` | string |
| `description` | string |
| `counterparty` | string |
| `walletId` | integer (int64) |
| `beneficiaryId` | integer (int64) |
| `payoutId` | integer (int64) |
| `splitRunId` | integer (int64) |
| `createdAt` | string (date-time) |
| `updatedAt` | string (date-time) |

**Errors:** `400`, `401`, `404`

#### `GET /api/v1/transactions/{id}/receipt`

Download a PDF receipt

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Response `200`:** string

**Errors:** `400`, `401`, `404`

### Notifications

In-app alerts for verification, splits, transfers and security events

#### `GET /api/v1/notifications`

List my notifications, newest first

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `page` | query | integer | no |
| `size` | query | integer | no |

**Response `200`:** PageResponseNotificationView

| Field | Type |
|---|---|
| `items` | array of NotificationView |
| `page` | integer |
| `size` | integer |
| `totalItems` | integer (int64) |
| `totalPages` | integer |

**Errors:** `400`, `401`

#### `GET /api/v1/notifications/unread-count`

Number of unread notifications

**Auth:** bearer token

**Response `200`:** UnreadCount

| Field | Type |
|---|---|
| `unread` | integer (int64) |

**Errors:** `401`

#### `POST /api/v1/notifications/{id}/read`

Mark a notification as read

**Auth:** bearer token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `id` | path | integer (int64) | yes |

**Response `200`:** NotificationView

| Field | Type |
|---|---|
| `id` | integer (int64) |
| `type` | enum: WELCOME, VERIFICATION_APPROVED, VERIFICATION_REJECTED, VERIFICATION_ACTION_REQUIRED, SALARY_ACCOUNT_READY, SALARY_RECEIVED, SPLIT_EXECUTED, SPLIT_PARTIAL, INSUFFICIENT_FUNDS, UPCOMING_SPLIT, TRANSFER_SUCCEEDED, TRANSFER_RETRYING, TRANSFER_FAILED, NEW_LOGIN, PASSWORD_CHANGED |
| `title` | string |
| `body` | string |
| `read` | boolean |
| `createdAt` | string (date-time) |

**Errors:** `400`, `401`, `404`, `409`, `422`

### Webhooks

Provider callbacks. Authenticated by HMAC signature, not by user token.

#### `POST /api/v1/webhooks/paystack`

Paystack webhook (x-paystack-signature = HMAC-SHA512 of the raw body)

**Auth:** none (public)

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `x-paystack-signature` | header | string | no |

**Request body**

Raw `application/json` body (string).

**Response `200`:** WebhookAck

| Field | Type |
|---|---|
| `status` | string |

**Errors:** `401`, `500`, `400`

### Admin

Admin visibility, sandbox test pay-ins, reconciliation and audit log (ROLE_ADMIN)

#### `GET /api/v1/admin/audit-logs`

Audit log, newest first (optionally for one user)

**Auth:** admin token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `userId` | query | integer (int64) | no |
| `page` | query | integer | no |

**Response `200`:** PageResponseAuditLog

| Field | Type |
|---|---|
| `items` | array of AuditLog |
| `page` | integer |
| `size` | integer |
| `totalItems` | integer (int64) |
| `totalPages` | integer |

**Errors:** `400`, `401`, `403`

#### `GET /api/v1/admin/ledger/trial-balance`

Ledger health: debits must equal credits; totals per account type

**Auth:** admin token

**Response `200`:** TrialBalance

| Field | Type |
|---|---|
| `byCurrency` | array of CurrencyBalance |
| `byAccountType` | array of AccountTypeTotal |

**Errors:** `401`, `403`

#### `GET /api/v1/admin/reconciliation`

Reconciliation findings, newest first

**Auth:** admin token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `page` | query | integer | no |

**Response `200`:** PageResponseReconciliation

| Field | Type |
|---|---|
| `items` | array of Reconciliation |
| `page` | integer |
| `size` | integer |
| `totalItems` | integer (int64) |
| `totalPages` | integer |

**Errors:** `400`, `401`, `403`

#### `POST /api/v1/admin/reconciliation/run`

Run payout reconciliation against the provider and the ledger trial balance now

**Auth:** admin token

**Response `200`:** ReconciliationRun

| Field | Type |
|---|---|
| `payouts` | ReconciliationResult |
| `ledgerImbalances` | array of Reconciliation |

**Errors:** `401`, `403`, `409`, `422`

#### `POST /api/v1/admin/reconciliation/statement`

Reconcile a provider statement (references, amounts, currency, status) against our records

**Auth:** admin token

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `reference` | string | yes | min length `1` |
| `amount` | integer (int64) | yes | > `0` |
| `currency` | string | yes | min length `1`, pattern `[A-Z]{3}` |
| `status` | string | yes | min length `1` |

```json
[
  {
    "reference": "pspl-r00000001-b00000001",
    "amount": 10000000,
    "currency": "NGN",
    "status": "SUCCESS"
  }
]
```

**Response `200`:** ReconciliationResult

| Field | Type |
|---|---|
| `checked` | integer |
| `matched` | integer |
| `mismatched` | integer |
| `autoResolved` | integer |
| `findings` | array of Reconciliation |

**Errors:** `400`, `401`, `403`, `409`, `422`

#### `GET /api/v1/admin/users`

All users with verification and salary account status

**Auth:** admin token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `page` | query | integer | no |
| `size` | query | integer | no |

**Response `200`:** PageResponseAdminUserView

| Field | Type |
|---|---|
| `items` | array of AdminUserView |
| `page` | integer |
| `size` | integer |
| `totalItems` | integer (int64) |
| `totalPages` | integer |

**Errors:** `400`, `401`, `403`

#### `GET /api/v1/admin/users/{userId}/payouts`

A user's payouts

**Auth:** admin token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `userId` | path | integer (int64) | yes |

**Response `200`:** array of PayoutView

**Errors:** `400`, `401`, `403`, `404`

#### `GET /api/v1/admin/users/{userId}/splits`

A user's split runs and outcomes

**Auth:** admin token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `userId` | path | integer (int64) | yes |
| `page` | query | integer | no |

**Response `200`:** PageResponseSplitRunView

| Field | Type |
|---|---|
| `items` | array of SplitRunView |
| `page` | integer |
| `size` | integer |
| `totalItems` | integer (int64) |
| `totalPages` | integer |

**Errors:** `400`, `401`, `403`, `404`

#### `POST /api/v1/admin/users/{userId}/test-payin`

Simulate a salary pay-in into a verified user's salary account (sandbox/testing)

**Auth:** admin token

**Parameters**

| Name | In | Type | Required |
|---|---|---|---|
| `userId` | path | integer (int64) | yes |

**Request body**

| Field | Type | Required | Rules |
|---|---|---|---|
| `amount` | integer (int64) | yes | max `100000000000`, > `0` |

```json
{
  "amount": 60000000
}
```

**Response `200`:** TestPayinResult

| Field | Type |
|---|---|
| `reference` | string |
| `amount` | integer (int64) |
| `status` | string |

**Errors:** `400`, `401`, `403`, `404`, `409`, `422`

## Webhook setup

Point Paystack (Test mode → Settings → API Keys & Webhooks) at `https://<host>/api/v1/webhooks/paystack`. Requests are accepted only with a valid `x-paystack-signature` (HMAC-SHA512 of the raw body with your secret key). Every `charge.success` is re-checked with Paystack before money is credited, and repeats are ignored.
