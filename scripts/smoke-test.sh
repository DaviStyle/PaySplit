#!/usr/bin/env bash
# End-to-end smoke test against a running PaySplit API (sandbox profile: SPRING_PROFILES_ACTIVE=sandbox).
# Usage: BASE=http://localhost:8080 LOG=app.log ./scripts/smoke-test.sh
# LOG must be the app's console log (the sandbox profile prints emails there so we can read the codes).
set -euo pipefail
BASE=${BASE:-http://localhost:8080}
LOG=${LOG:?set LOG to the application log file}
EMAIL="ada.$(date +%s)@example.com"
PASS='Str0ng!Pass'
NIN="7$(date +%s | tail -c 11 | head -c 10)"   # sandbox: one identity per account, so use a fresh one each run
j() { python3 -c "import sys,json; d=json.load(sys.stdin); print(eval('d'+sys.argv[1]))" "$1"; }
code_for() { sleep 1; grep -A3 "to=$1" "$LOG" | grep -oE 'code to [a-z ]+: [0-9]{6}' | tail -1 | grep -oE '[0-9]{6}'; }

echo "1. register";      curl -sf -X POST $BASE/api/v1/auth/register -H 'Content-Type: application/json' -d "{\"firstName\":\"Ada\",\"lastName\":\"Obi\",\"email\":\"$EMAIL\",\"password\":\"$PASS\",\"confirmPassword\":\"$PASS\"}" >/dev/null
CODE=$(code_for "$EMAIL")
echo "2. verify email";  curl -sf -X POST $BASE/api/v1/auth/verify-email -H 'Content-Type: application/json' -d "{\"email\":\"$EMAIL\",\"code\":\"$CODE\"}" >/dev/null
TOKEN=$(curl -sf -X POST $BASE/api/v1/auth/login -H 'Content-Type: application/json' -d "{\"email\":\"$EMAIL\",\"password\":\"$PASS\"}" | j "['accessToken']")
A=(-H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json')
echo "3. profile";       curl -sf -X PATCH $BASE/api/v1/me "${A[@]}" -d '{"country":"NG","phone":"08012345678","salaryDay":25,"expectedSalaryAmount":60000000}' >/dev/null
echo "4. KYC identity";  curl -sf -X POST $BASE/api/v1/kyc/identity "${A[@]}" -d '{"idType":"NIN","idNumber":"'$NIN'"}' | j "['status']"
echo "5. KYC liveness";  curl -sf -X POST $BASE/api/v1/kyc/liveness "${A[@]}" -d '{"idNumber":"'$NIN'","selfieImage":"aGVsbG8="}' | j "['status']"
sleep 2
echo "6. salary account"; curl -sf $BASE/api/v1/salary-account "${A[@]}" | j "['status']"
W=$(curl -sf -X POST $BASE/api/v1/wallets "${A[@]}" -d '{"name":"Savings","category":"SAVINGS","targetAmount":240000000}' | j "['id']")
M=$(curl -sf -X POST $BASE/api/v1/beneficiaries "${A[@]}" -d '{"name":"Mum","category":"FAMILY","bankName":"Zenith Bank","bankCode":"057","accountNumber":"1000000001"}' | j "['id']")
T=$(curl -sf -X POST $BASE/api/v1/wallets "${A[@]}" -d '{"name":"Tithe","category":"OTHER"}' | j "['id']")
echo "7. rules: 10% tithe, 100,000 to Mum, 200,000 savings"
curl -sf -X POST $BASE/api/v1/split-rules "${A[@]}" -d "{\"name\":\"Tithe\",\"type\":\"PERCENTAGE\",\"amount\":1000,\"walletId\":$T,\"priority\":1,\"activate\":true}" >/dev/null
curl -sf -X POST $BASE/api/v1/split-rules "${A[@]}" -d "{\"name\":\"Mum\",\"type\":\"FIXED\",\"amount\":10000000,\"beneficiaryId\":$M,\"priority\":2,\"activate\":true}" >/dev/null
curl -sf -X POST $BASE/api/v1/split-rules "${A[@]}" -d "{\"name\":\"Save\",\"type\":\"FIXED\",\"amount\":20000000,\"walletId\":$W,\"priority\":3,\"activate\":true}" >/dev/null
echo "8. preview 600,000"; curl -sf "$BASE/api/v1/split-rules/preview?amount=60000000" "${A[@]}" | j "['remainingAmount']"
ADMIN=$(curl -sf -X POST $BASE/api/v1/auth/login -H 'Content-Type: application/json' -d '{"email":"admin@paysplit.local","password":"Admin#12345"}' | j "['accessToken']")
UID_=$(curl -sf $BASE/api/v1/me "${A[@]}" | j "['id']")
echo "9. admin test pay-in 600,000 -> automatic split"
curl -sf -X POST $BASE/api/v1/admin/users/$UID_/test-payin -H "Authorization: Bearer $ADMIN" -H 'Content-Type: application/json' -d '{"amount":60000000}' >/dev/null
sleep 4
echo "10. run now again (must be 409)"; curl -s -o /dev/null -w '%{http_code}\n' -X POST $BASE/api/v1/splits/run-now "${A[@]}"
echo "11. dashboard";    curl -sf $BASE/api/v1/dashboard "${A[@]}" | python3 -c "import sys,json; d=json.load(sys.stdin); print('salary', d['salaryBalance'], 'wallets', d['walletsBalance'], 'split', d['lastSplit']['status'])"
echo "12. history";      curl -sf "$BASE/api/v1/transactions?size=10" "${A[@]}" | python3 -c "import sys,json; [print(' ', t['type'], t['amount'], t['status']) for t in json.load(sys.stdin)['items']]"
echo "13. trial balance"; curl -sf $BASE/api/v1/admin/ledger/trial-balance -H "Authorization: Bearer $ADMIN" | j "['byCurrency']"
echo "14. statement csv"; curl -sf "$BASE/api/v1/statements?from=$(date +%Y-01-01)&to=$(date +%Y-12-31)&format=csv" "${A[@]}" | head -3
echo "15. statement pdf + receipt"
curl -sf "$BASE/api/v1/statements?from=$(date +%Y-01-01)&to=$(date +%Y-12-31)&format=pdf" "${A[@]}" | head -c 5; echo
TX=$(curl -sf "$BASE/api/v1/transactions?type=BENEFICIARY_TRANSFER" "${A[@]}" | j "['items'][0]['id']")
curl -sf "$BASE/api/v1/transactions/$TX/receipt" "${A[@]}" | head -c 5; echo
echo "16. other user cannot see this transaction (404)"
curl -s -o /dev/null -w '%{http_code}\n' "$BASE/api/v1/transactions/$TX" -H "Authorization: Bearer $ADMIN"
echo "17. no token (401)"; curl -s -o /dev/null -w '%{http_code}\n' "$BASE/api/v1/wallets"
echo OK
