"""Generates docs/api/api-reference.md from the OpenAPI spec, so the readable reference never drifts from the code.
Usage: curl -s localhost:8080/v3/api-docs > docs/api/openapi.json && python3 scripts/gen-api-reference.py"""
import json, sys

SPEC = sys.argv[1] if len(sys.argv) > 1 else "docs/api/openapi.json"
OUT = sys.argv[2] if len(sys.argv) > 2 else "docs/api/api-reference.md"
d = json.load(open(SPEC))
S = d["components"]["schemas"]
TAG_ORDER = ["Auth", "Profile", "KYC", "Salary account", "Wallets", "Beneficiaries", "Split rules", "Splits",
             "Payouts", "Dashboard", "History", "Notifications", "Webhooks", "Admin"]
SAMPLES = {"email": "ada@example.com", "password": "Str0ng!Pass", "confirmPassword": "Str0ng!Pass",
           "newPassword": "N3w!Passw0rd", "firstName": "Ada", "lastName": "Obi", "code": "123456",
           "phone": "08012345678", "country": "NG", "idNumber": "70123456789", "selfieImage": "<base64 JPEG>",
           "bankCode": "057", "bankName": "Zenith Bank", "accountNumber": "0123456789", "name": "Savings",
           "refreshToken": "<refresh token>", "reference": "pspl-r00000001-b00000001", "currency": "NGN"}


# Real request bodies (the same ones the Postman collection and scripts/check-api-docs.py send successfully)
EXAMPLES = {
    "CreateSplitRuleRequest": {"name": "Tithe", "type": "PERCENTAGE", "amount": 1000, "walletId": 1, "priority": 1, "activate": True},
    "UpdateSplitRuleRequest": {"name": "Tithe", "amount": 1500, "priority": 2},
    "CreateBeneficiaryRequest": {"name": "Mum", "category": "FAMILY", "bankName": "Zenith Bank", "bankCode": "057", "accountNumber": "0123456789"},
    "UpdateBeneficiaryRequest": {"name": "Mummy"},
    "CreateWalletRequest": {"name": "Savings", "category": "SAVINGS", "targetAmount": 240000000},
    "UpdateWalletRequest": {"name": "House savings"},
    "IdentityRequest": {"idType": "NIN", "idNumber": "70123456789"},
    "LivenessRequest": {"idNumber": "70123456789", "selfieImage": "<base64 JPEG selfie>"},
    "UpdateProfileRequest": {"country": "NG", "phone": "08012345678", "salaryDay": 25, "expectedSalaryAmount": 60000000},
    "WithdrawRequest": {"amount": 100000},
    "TestPayinRequest": {"amount": 60000000},
    "ExternalTransactionRequest": {"reference": "pspl-r00000001-b00000001", "amount": 10000000, "currency": "NGN", "status": "SUCCESS"},
}


def example(sch):
    name = sch.get("$ref", "").split("/")[-1]
    if name in EXAMPLES:
        return EXAMPLES[name]
    items = sch.get("items", {})
    if items.get("$ref", "").split("/")[-1] in EXAMPLES:
        return [EXAMPLES[items["$ref"].split("/")[-1]]]
    return sample(sch)


def ref(s):
    while s and "$ref" in s:
        s = S[s["$ref"].split("/")[-1]]
    return s or {}


def tname(s):
    if "$ref" in s:
        return s["$ref"].split("/")[-1]
    t = s.get("type", "object")
    if t == "array":
        return "array of " + tname(s.get("items", {}))
    if s.get("enum"):
        return "enum: " + ", ".join(s["enum"])
    return t + (f" ({s['format']})" if s.get("format") in ("int64", "date-time", "date") else "")


def rules(s):
    r = []
    for k, label in (("minLength", "min length"), ("maxLength", "max length"), ("minimum", "min"),
                     ("maximum", "max"), ("pattern", "pattern")):
        if k in s and not (k == "minLength" and s[k] == 0):
            r.append(f"{label} `{s[k]}`")
    if s.get("exclusiveMinimum") is not None:
        r.append(f"> `{s['exclusiveMinimum']}`")
    return ", ".join(r)


def sample(s, name="", depth=0):
    s2 = ref(s)
    if depth > 3:
        return {}
    if s2.get("enum"):
        return s2["enum"][0]
    t = s2.get("type")
    if t == "object" or "properties" in s2:
        return {k: sample(v, k, depth + 1) for k, v in s2.get("properties", {}).items()}
    if t == "array":
        return [sample(s2.get("items", {}), name, depth + 1)]
    if name in SAMPLES:
        return SAMPLES[name]
    if t == "integer":
        return 1000 if name == "amount" and False else (60000000 if "amount" in name.lower() else 1)
    if t == "boolean":
        return True
    if s2.get("format") == "date":
        return "2026-12-25"
    return "string"


def fields_table(schema, out, response=False):
    s = ref(schema)
    props = s.get("properties", {})
    if not props:
        return
    req = set(s.get("required", []))
    if response:
        out.append("| Field | Type |\n|---|---|")
        for k, v in props.items():
            out.append(f"| `{k}` | {tname(v)} |")
    else:
        out.append("| Field | Type | Required | Rules |\n|---|---|---|---|")
        for k, v in props.items():
            out.append(f"| `{k}` | {tname(v)} | {'yes' if k in req else 'no'} | {rules(ref(v)) if '$ref' not in v else ''} |")
    out.append("")


out = [f"# PaySplit API reference\n",
       "_Generated from the OpenAPI spec by `scripts/gen-api-reference.py`. Do not edit by hand: change the code, then regenerate._\n",
       "## Basics\n",
       "- **Base URL:** `https://<your-render-service>.onrender.com` (local: `http://localhost:8080`). All paths start with `/api/v1`.",
       "- **Auth:** call `POST /api/v1/auth/login` and send `Authorization: Bearer <accessToken>` on every other call. Access tokens last 15 minutes; get a new one with `POST /api/v1/auth/refresh`.",
       "- **Money:** every amount is an integer in **kobo** (`60000000` = ₦600,000.00). Percentages are **basis points** (`1000` = 10%).",
       "- **Null fields** are left out of responses.",
       "- **Ownership:** you only ever see your own data. Someone else's id returns `404`.",
       "- **Idempotency:** `POST /wallets/{id}/withdraw` needs an `Idempotency-Key` header (any unique string, e.g. a UUID). Sending the same key again never moves money twice.",
       "- **Rate limits:** auth endpoints 10 requests/minute per IP, sensitive endpoints 30/minute → `429 RATE_LIMITED`.",
       "- **Interactive docs:** `/swagger-ui.html`. **Machine-readable spec:** `/v3/api-docs` or [`openapi.json`](openapi.json).\n",
       "## Errors\n",
       "Every error has the same shape:\n",
       "```json\n" + json.dumps({"timestamp": "2026-12-06T07:00:00Z", "status": 400, "code": "VALIDATION_FAILED",
                                  "message": "Some fields are invalid", "path": "/api/v1/wallets",
                                  "fieldErrors": {"name": "must not be blank"}}, indent=2) + "\n```\n",
       "| Status | Meaning | Example codes |\n|---|---|---|",
       "| 400 | Invalid input | `VALIDATION_FAILED`, `BAD_REQUEST`, `INVALID_RANGE` |",
       "| 401 | Not logged in, or token expired | `UNAUTHORIZED`, `INVALID_CREDENTIALS` |",
       "| 403 | Not allowed | `FORBIDDEN`, `EMAIL_NOT_VERIFIED` |",
       "| 404 | Not found (or not yours) | `NOT_FOUND` |",
       "| 409 | Conflicts with current state | `SPLIT_ALREADY_RAN`, `LEDGER_REFERENCE_CONFLICT`, `KYC_ID_IN_USE` |",
       "| 422 | Business rule refused | `KYC_REQUIRED`, `INSUFFICIENT_FUNDS`, `OVER_ALLOCATED`, `NO_ACTIVE_RULES` |",
       "| 429 | Too many requests | `RATE_LIMITED` |\n",
       "## Endpoints\n"]

by_tag = {}
for path, item in d["paths"].items():
    for method, op in item.items():
        if method in ("get", "post", "put", "patch", "delete"):
            by_tag.setdefault(op.get("tags", ["Other"])[0], []).append((path, method.upper(), op))
tags = {t["name"]: t.get("description", "") for t in d.get("tags", [])}
order = TAG_ORDER + sorted(t for t in by_tag if t not in TAG_ORDER)
out.append("| Area | Endpoints |\n|---|---|")
for t in order:
    if t in by_tag:
        out.append(f"| [{t}](#{t.lower().replace(' ', '-')}) | {len(by_tag[t])} |")
out.append("")

for t in order:
    if t not in by_tag:
        continue
    out.append(f"### {t}\n\n{tags.get(t, '')}\n")
    for path, method, op in sorted(by_tag[t], key=lambda x: (x[0], x[1])):
        public = op.get("security") == []
        out.append(f"#### `{method} {path}`\n\n{op.get('summary', '')}\n")
        out.append(f"**Auth:** {'none (public)' if public else ('admin token' if path.startswith('/api/v1/admin') else 'bearer token')}\n")
        params = op.get("parameters", [])
        if params:
            out.append("**Parameters**\n\n| Name | In | Type | Required |\n|---|---|---|---|")
            for p in params:
                out.append(f"| `{p['name']}` | {p['in']} | {tname(p.get('schema', {}))} | {'yes' if p.get('required') else 'no'} |")
            out.append("")
        body = op.get("requestBody", {}).get("content", {})
        if body:
            mt, c = next(iter(body.items()))
            sch = c.get("schema", {})
            out.append("**Request body**\n")
            if ref(sch).get("properties") or ref(sch).get("items"):
                fields_table(sch if ref(sch).get("properties") else ref(sch).get("items", {}), out)
                out.append("```json\n" + json.dumps(example(sch), indent=2, ensure_ascii=False) + "\n```\n")
            else:
                out.append(f"Raw `{mt}` body ({tname(sch)}).\n")
        ok = [(c, r) for c, r in op["responses"].items() if c.startswith("2")]
        for code, r in ok:
            cont = r.get("content", {})
            if cont:
                sch = next(iter(cont.values())).get("schema", {})
                out.append(f"**Response `{code}`:** {tname(sch)}\n")
                if ref(sch).get("properties"):
                    fields_table(sch, out, response=True)
            else:
                out.append(f"**Response `{code}`:** {r.get('description', '')}\n")
        errs = [c for c in op["responses"] if not c.startswith("2")]
        if errs:
            out.append("**Errors:** " + ", ".join(f"`{c}`" for c in errs) + "\n")

out.append("## Webhook setup\n")
out.append("Point Paystack (Test mode → Settings → API Keys & Webhooks) at `https://<host>/api/v1/webhooks/paystack`. "
           "Requests are accepted only with a valid `x-paystack-signature` (HMAC-SHA512 of the raw body with your secret key). "
           "Every `charge.success` is re-checked with Paystack before money is credited, and repeats are ignored.\n")
open(OUT, "w").write("\n".join(out))
print("wrote", OUT, sum(len(v) for v in by_tag.values()), "endpoints")
