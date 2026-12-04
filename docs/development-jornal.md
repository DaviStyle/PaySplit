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
