# System design

## Big picture

```
            ┌──────────── PaySplit API (Spring Boot) ────────────┐
 Client ──► │ auth · me · kyc · wallets · beneficiaries · rules   │
 (JWT)      │ splits · payouts · transactions · statements · admin│
            │                                                     │
 Paystack ─►│ /webhooks/paystack ─► WebhookService                │
 (signed)   │        │ verify signature + re-fetch pay-in          │
            │        ▼                                            │
            │   PayinService ──(SalaryReceived event)──► SplitExecutionService
            │        │ ledger: PROVIDER_CASH → USER_SALARY        │   │ AllocationEngine (pure maths)
            │        ▼                                            │   ▼
            │   LedgerService (double entry, immutable) ◄─────────┤ wallets: SALARY → WALLET
            │        ▲                                            │ beneficiaries: SALARY → PAYOUTS_IN_TRANSIT
            │        │                                            │   │ (SplitCompleted event)
            │   PayoutService ── transfer ──► PaymentProvider ────┼──►│ Paystack /transfer
            │        ▲ retries, webhooks, reconciliation          │
            └────────┼────────────────────────────────────────────┘
                     │
              PostgreSQL (Neon) ── Flyway migrations, unique constraints, row locks, append-only triggers
```

External services sit behind ports: `PaymentProvider` (Paystack or Sandbox), `VerificationProvider` (Dojah or Sandbox), and `EmailSender` (Resend or Log).

## The salary journey

1. **Sign up → verify email → log in.** The verification code is 6 digits, HMAC-hashed, valid 15 minutes, with 5 attempts and a 60-second resend cooldown.
2. **KYC.**
   - Step 1, `POST /kyc/identity`: Dojah looks up the NIN or BVN. Only an HMAC and the last 4 digits are stored.
   - Step 2, `POST /kyc/liveness`: the selfie is matched against the ID photo.
   - On approval, a `KycApprovedEvent` fires and the user's **dedicated virtual account** is opened at Paystack.
3. **Set up money destinations:** wallets (internal pots) and beneficiaries (the bank account is resolved with Paystack and stored encrypted).
4. **Rules:** PERCENTAGE (basis points of salary) or FIXED (kobo), with a priority. Activation checks that the active rules total no more than 100% and fit the expected salary.
5. **Salary arrives.**
   - Paystack sends `charge.success` (channel `dedicated_nuban`). We check the signature, re-fetch the transaction, and compare amount, currency and customer.
   - Then we post `PROVIDER_CASH → USER_SALARY` and publish `SalaryReceivedEvent`.
6. **Split.** `SplitExecutionService` locks the user's salary account, checks that no run exists for this `(user, YYYY-MM)`, and runs the engine.
   - Each wallet allocation is posted `SALARY → WALLET`.
   - Each beneficiary allocation is posted `SALARY → PAYOUTS_IN_TRANSIT` and creates a `Payout` (PENDING).
7. **Payout.**
   - Atomic claim: `UPDATE ... WHERE status IN (PENDING, RETRYING)`.
   - The Paystack transfer is called **outside** the database transaction, using reference `pspl-r{run}-b{beneficiary}`.
   - The result is applied under a row lock:
     - SUCCESS: `IN_TRANSIT → PROVIDER_CASH`.
     - FAILED: `IN_TRANSIT → SALARY`, so the money comes back.
     - REVERSED later: `PROVIDER_CASH → SALARY`.
     - Timeout: RETRYING, with backoff of 30 s, 1, 2, 4 minutes and so on, up to 5 attempts.
8. **Reconciliation** (every 30 minutes):
   - re-asks Paystack about payouts stuck in PROCESSING;
   - checks that the ledger balances and that `PAYOUTS_IN_TRANSIT` equals open payouts;
   - lets an admin upload a provider statement to match it line by line.

## Why money can't be created or lost

| Risk | Guard |
|---|---|
| Rounding creates kobo | Percentages round down with BigInteger, and the remainder stays in salary. The engine checks `allocated + remaining == available` |
| Unbalanced entry | `LedgerService` rejects any entry where debits ≠ credits. Every line has exactly one side greater than 0 (a DB CHECK) |
| Editing history | Hibernate `@Immutable` plus Postgres triggers that reject UPDATE and DELETE on `journal_lines`, `journal_entries` and `audit_logs` |
| Same webhook twice | `webhook_events` is unique on (provider, payload hash). `payins` is unique on (provider, reference). Ledger reference `PAYIN-{provider}-{ref}` is unique |
| Same reference, different amount | The ledger stores a payload hash. The same reference with a different payload gets 409 `LEDGER_REFERENCE_CONFLICT` |
| Split runs twice (scheduler + webhook + button) | Unique `(user_id, cycle_key)` plus `SELECT ... FOR UPDATE` on the salary account before checking |
| Transfer sent twice | Deterministic reference (Paystack rejects duplicates), an atomic claim, and the provider call outside the transaction |
| Wallet or salary goes negative | Accounts are locked in id order (no deadlocks), and the balance is checked before posting |

## Ledger accounts

| Code | Type | Normal side | Meaning |
|---|---|---|---|
| `SYSTEM:PROVIDER_CASH:NGN` | asset | debit | money held at Paystack |
| `SYSTEM:PAYOUTS_IN_TRANSIT:NGN` | liability | credit | promised to beneficiaries, not yet confirmed |
| `USER:{id}:SALARY:NGN` | liability | credit | user's unallocated salary |
| `WALLET:{id}` | liability | credit | user's savings pot |

Trial balance: total debits = total credits per currency (`GET /api/v1/admin/ledger/trial-balance`).

## Security

- Every user-owned query is scoped by `userId` from the JWT `sub` claim, so another user's ids return **404**, not 403. We don't reveal that the id exists.
- Admin routes require `ROLE_ADMIN`.
- Rate limits per IP: auth endpoints 10 per minute, sensitive endpoints 30 per minute.
- Passwords use BCrypt(12). Account numbers use AES-256-GCM. NIN/BVN are stored as HMAC-SHA256 only.
- Login does not reveal whether an email exists (dummy hash, generic errors). A new-login alert email is sent.
- Logs never contain tokens, codes, full account numbers or ID numbers.
