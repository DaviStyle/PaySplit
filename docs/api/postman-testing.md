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
