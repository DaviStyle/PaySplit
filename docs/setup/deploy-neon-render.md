# Deploy: Neon (database) + Render (API)

Total time: about 20 minutes. Both are free.

## 1. Neon database

1. Sign up at neon.tech, then **Create project**. Pick a region close to Render's (for example Frankfurt for both).
2. Open **Connection details** and copy the connection string. It looks like:
   `postgresql://neondb_owner:AbC123@ep-cool-name-123456.eu-central-1.aws.neon.tech/neondb?sslmode=require`
3. Split it into three values for Spring:
   - `DB_URL` = `jdbc:postgresql://ep-cool-name-123456.eu-central-1.aws.neon.tech/neondb?sslmode=require`
     (add `jdbc:` at the front and **remove** `user:password@`)
   - `DB_USERNAME` = `neondb_owner`
   - `DB_PASSWORD` = `AbC123`

You don't need to create any tables. Flyway creates them on the first start.

## 2. Secrets to generate

```bash
openssl rand -base64 48   # -> JWT_SECRET
openssl rand -base64 32   # -> DATA_ENCRYPTION_KEY (must decode to 32 bytes)
```

No openssl? Run `[Convert]::ToBase64String((1..32|%{Get-Random -Max 256}))` in PowerShell for the 32-byte key.

**Never change `DATA_ENCRYPTION_KEY` after users exist.** Saved beneficiary account numbers are encrypted with it.

## 3. Render web service

1. Push the code to GitHub.
2. In Render, go to **New → Web Service** and pick the repo. Runtime: **Docker**. Plan: **Free**. Health check path: `/actuator/health`.
   (Or use **New → Blueprint**, which reads `render.yaml`.)
3. Under **Environment**, add:

| Key | Value |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | from Neon |
| `JWT_SECRET`, `DATA_ENCRYPTION_KEY` | from step 2 |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | your admin login (8+ characters, with upper, lower, digit and symbol) |
| `PAYMENTS_PROVIDER` | `paystack` (or `sandbox` for a demo with no Paystack). Paystack dedicated accounts only work once Paystack has enabled Dedicated NUBAN for your business; until then the salary account shows `FAILED` with "Dedicated NUBAN is not available for your business" |
| `PAYSTACK_SECRET_KEY` | your **new** `sk_test_...` key (roll the old one first) |
| `KYC_PROVIDER` | `dojah` (or `sandbox`) |
| `KYC_REQUIRE_NAME_MATCH` | `true` by default. Set `false` with `KYC_PROVIDER=sandbox`, because the sandbox always returns the name "Test User" |
| `DOJAH_APP_ID`, `DOJAH_SECRET_KEY` | from the Dojah dashboard (sandbox keys). Dojah's sign-up only accepts a business email; without one, use `KYC_PROVIDER=sandbox` |
| `EMAIL_PROVIDER` | `resend` plus `RESEND_API_KEY` (free at resend.com; recommended so emails are really sent). Without your own domain, Resend only delivers to the email you signed up with, so register in the demo with that email. `log` prints emails to Render's Logs instead |
| `PUBLIC_BASE_URL` | `https://<your-service>.onrender.com` |

4. Deploy. The first build takes about 5 minutes. Then open `https://<your-service>.onrender.com/swagger-ui.html`.

## 4. Paystack webhook

In the Paystack Dashboard, go to **Settings → API Keys & Webhooks** (Test mode) and set:
- **Test Webhook URL:** `https://<your-service>.onrender.com/api/v1/webhooks/paystack`

## 5. Check it works

```bash
curl https://<your-service>.onrender.com/actuator/health     # {"status":"UP"}
```

Then run the Postman collection with `baseUrl` set to the Render URL.

## Demo tip

Render's free tier sleeps after 15 minutes. Open the health URL a minute before recording the demo so it is awake.

If the real Dojah or Paystack sandbox is slow or down during the demo, set `KYC_PROVIDER=sandbox` and/or `PAYMENTS_PROVIDER=sandbox` and redeploy. To simulate salary arriving without a real bank transfer, use the admin endpoint `POST /api/v1/admin/users/{id}/test-payin`. It works with either provider, and every pay-in it creates is labelled `ADMIN_TEST` in the pay-in record, the ledger and the audit log, so it can never be confused with real money.
