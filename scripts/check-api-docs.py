# Checks that the API documentation is accurate: calls all documented endpoints on a running API
# (sandbox profile) and compares status codes and response fields with the live OpenAPI spec.
# Usage: curl -s localhost:8080/v3/api-docs > spec.json && python3 scripts/check-api-docs.py app.log spec.json
import json, re, subprocess, sys, time, urllib.request, urllib.error, uuid
BASE="http://localhost:8080"; LOG=sys.argv[1]; spec=json.load(open(sys.argv[2]))
schemas=spec['components']['schemas']
def call(m,p,body=None,tok=None,headers=None):
    r=urllib.request.Request(BASE+p,method=m,data=None if body is None else json.dumps(body).encode())
    r.add_header('Content-Type','application/json')
    if tok: r.add_header('Authorization','Bearer '+tok)
    for k,v in (headers or {}).items(): r.add_header(k,v)
    try:
        with urllib.request.urlopen(r) as resp: return resp.status, resp.read(), resp.headers.get('Content-Type','')
    except urllib.error.HTTPError as e: return e.code, e.read(), e.headers.get('Content-Type','')
def resolve(s):
    while s and '$ref' in s: s=schemas[s['$ref'].split('/')[-1]]
    return s or {}
seen={}; problems=[]
def check(m,tmpl,path,body=None,tok=None,expect=None,headers=None):
    st,raw,ct=call(m,path,body,tok,headers)
    op=spec['paths'][tmpl][m.lower()]
    seen[(m,tmpl)]=st
    if str(st) not in op['responses']: problems.append(f"{m} {tmpl}: got {st}, documented {list(op['responses'])} :: {raw[:150]}")
    if expect and st!=expect: problems.append(f"{m} {tmpl}: expected {expect} got {st} :: {raw[:200]}")
    if st<300 and 'json' in ct and raw:
        data=json.loads(raw); doc=op['responses'][str(st)].get('content',{})
        sch=resolve(next(iter(doc.values()))['schema']) if doc else {}
        if sch.get('type')=='array' or 'items' in sch: sch=resolve(sch.get('items')); data=data[0] if isinstance(data,list) and data else {}
        props=set(sch.get('properties',{}))
        if props and isinstance(data,dict):
            extra=set(data)-props; missing=props-set(data)
            if extra or missing: problems.append(f"{m} {tmpl}: response keys differ, undocumented={extra} documented-but-absent={missing}")
        elif not props and isinstance(data,dict) and data: problems.append(f"{m} {tmpl}: response schema has no properties documented (returns {list(data)[:8]})")
    return st, (json.loads(raw) if raw and 'json' in ct else raw)
def code(email):
    for _ in range(30):
        out=subprocess.run(f"grep -A3 'to={email}' {LOG} | grep -oE '[0-9]{{6}}' | tail -1",shell=True,capture_output=True,text=True).stdout.strip()
        if out: return out
        time.sleep(0.3)
email=f"doc.{uuid.uuid4().hex[:8]}@example.com"; P="Str0ng!Pass"
check('POST','/api/v1/auth/register','/api/v1/auth/register',{"firstName":"Ada","lastName":"Obi","email":email,"password":P,"confirmPassword":P})
check('POST','/api/v1/auth/resend-verification','/api/v1/auth/resend-verification',{"email":email})
check('POST','/api/v1/auth/verify-email','/api/v1/auth/verify-email',{"email":email,"code":code(email)},expect=200)
_,t=check('POST','/api/v1/auth/login','/api/v1/auth/login',{"email":email,"password":P},expect=200); tok=t['accessToken']
_,t2=check('POST','/api/v1/auth/refresh','/api/v1/auth/refresh',{"refreshToken":t['refreshToken']},expect=200); tok=t2['accessToken']
_,a=check('POST','/api/v1/auth/login','/api/v1/auth/login',{"email":"admin@paysplit.local","password":"Admin#12345"}); adm=a['accessToken']
_,me=check('GET','/api/v1/me','/api/v1/me',tok=tok,expect=200)
check('PATCH','/api/v1/me','/api/v1/me',{"country":"NG","phone":"08012345678","salaryDay":25,"expectedSalaryAmount":60000000},tok,200)
check('GET','/api/v1/me/export','/api/v1/me/export',tok=tok,expect=200)
nin="7"+str(int(time.time()*1000))[-10:]
check('POST','/api/v1/kyc/identity','/api/v1/kyc/identity',{"idType":"NIN","idNumber":nin},tok)
check('POST','/api/v1/kyc/liveness','/api/v1/kyc/liveness',{"idNumber":nin,"selfieImage":"aGVsbG8="},tok)
check('GET','/api/v1/kyc','/api/v1/kyc',tok=tok,expect=200); time.sleep(2)
check('GET','/api/v1/salary-account','/api/v1/salary-account',tok=tok,expect=200)
check('POST','/api/v1/salary-account/provision','/api/v1/salary-account/provision',tok=tok)
_,w=check('POST','/api/v1/wallets','/api/v1/wallets',{"name":"Savings","category":"SAVINGS"},tok,201); W=w['id']
check('GET','/api/v1/wallets','/api/v1/wallets',tok=tok,expect=200)
check('GET','/api/v1/wallets/{id}',f'/api/v1/wallets/{W}',tok=tok,expect=200)
check('PATCH','/api/v1/wallets/{id}',f'/api/v1/wallets/{W}',{"name":"Savings 2"},tok,200)
check('GET','/api/v1/beneficiaries/banks','/api/v1/beneficiaries/banks',tok=tok,expect=200)
_,b=check('POST','/api/v1/beneficiaries','/api/v1/beneficiaries',{"name":"Mum","category":"FAMILY","bankName":"Zenith Bank","bankCode":"057","accountNumber":"1000000001"},tok,201); B=b['id']
check('GET','/api/v1/beneficiaries','/api/v1/beneficiaries',tok=tok,expect=200)
check('GET','/api/v1/beneficiaries/{id}',f'/api/v1/beneficiaries/{B}',tok=tok,expect=200)
check('PATCH','/api/v1/beneficiaries/{id}',f'/api/v1/beneficiaries/{B}',{"name":"Mummy"},tok,200)
_,r1=check('POST','/api/v1/split-rules','/api/v1/split-rules',{"name":"Save","type":"PERCENTAGE","amount":2000,"walletId":W,"priority":1},tok,201); R=r1['id']
check('POST','/api/v1/split-rules/{id}/activate',f'/api/v1/split-rules/{R}/activate',None,tok,200)
check('POST','/api/v1/split-rules','/api/v1/split-rules',{"name":"Mum","type":"FIXED","amount":10000000,"beneficiaryId":B,"priority":2,"activate":True},tok,201)
check('GET','/api/v1/split-rules','/api/v1/split-rules',tok=tok,expect=200)
check('GET','/api/v1/split-rules/{id}',f'/api/v1/split-rules/{R}',tok=tok,expect=200)
check('PATCH','/api/v1/split-rules/{id}',f'/api/v1/split-rules/{R}',{"name":"Save more"},tok,200)
check('GET','/api/v1/split-rules/preview','/api/v1/split-rules/preview?amount=60000000',tok=tok,expect=200)
check('POST','/api/v1/admin/users/{userId}/test-payin',f"/api/v1/admin/users/{me['id']}/test-payin",{"amount":60000000},adm,200); time.sleep(4)
check('POST','/api/v1/splits/run-now','/api/v1/splits/run-now',None,tok,409)
_,runs=check('GET','/api/v1/splits','/api/v1/splits',tok=tok,expect=200)
check('GET','/api/v1/splits/{id}',f"/api/v1/splits/{runs['items'][0]['id']}",tok=tok,expect=200)
_,po=check('GET','/api/v1/payouts','/api/v1/payouts',tok=tok,expect=200)
if po: check('GET','/api/v1/payouts/{id}',f"/api/v1/payouts/{po[0]['id']}",tok=tok,expect=200)
check('POST','/api/v1/wallets/{id}/withdraw',f'/api/v1/wallets/{W}/withdraw',{"amount":100000},tok,200,{"Idempotency-Key":str(uuid.uuid4())})
check('GET','/api/v1/dashboard','/api/v1/dashboard',tok=tok,expect=200)
_,tx=check('GET','/api/v1/transactions','/api/v1/transactions',tok=tok,expect=200)
TX=tx['items'][0]['id']
check('GET','/api/v1/transactions/{id}',f'/api/v1/transactions/{TX}',tok=tok,expect=200)
check('GET','/api/v1/transactions/{id}/receipt',f'/api/v1/transactions/{TX}/receipt',tok=tok,expect=200)
y=time.strftime('%Y'); check('GET','/api/v1/statements','/api/v1/statements?from=%s-01-01&to=%s-12-31&format=csv'%(y,y),tok=tok,expect=200)
_,n=check('GET','/api/v1/notifications','/api/v1/notifications',tok=tok,expect=200)
check('GET','/api/v1/notifications/unread-count','/api/v1/notifications/unread-count',tok=tok,expect=200)
if n['items']: check('POST','/api/v1/notifications/{id}/read',f"/api/v1/notifications/{n['items'][0]['id']}/read",None,tok)
check('POST','/api/v1/split-rules/{id}/pause',f'/api/v1/split-rules/{R}/pause',None,tok,200)
check('DELETE','/api/v1/split-rules/{id}',f'/api/v1/split-rules/{R}',None,tok)
_,w2=check('POST','/api/v1/wallets','/api/v1/wallets',{"name":"Tmp","category":"OTHER"},tok,201)
check('DELETE','/api/v1/wallets/{id}',f"/api/v1/wallets/{w2['id']}",None,tok)
_,b2=check('POST','/api/v1/beneficiaries','/api/v1/beneficiaries',{"name":"Tmp","category":"OTHER","bankName":"Zenith Bank","bankCode":"057","accountNumber":"1000000002"},tok,201)
check('DELETE','/api/v1/beneficiaries/{id}',f"/api/v1/beneficiaries/{b2['id']}",None,tok)
for p in ['/api/v1/admin/users','/api/v1/admin/ledger/trial-balance','/api/v1/admin/reconciliation','/api/v1/admin/audit-logs',f"/api/v1/admin/users/{me['id']}/splits",f"/api/v1/admin/users/{me['id']}/payouts"]:
    check('GET',re.sub(r'/users/\d+/','/users/{userId}/',p),p,tok=adm,expect=200)
check('POST','/api/v1/admin/reconciliation/run','/api/v1/admin/reconciliation/run',None,adm,200)
check('POST','/api/v1/admin/reconciliation/statement','/api/v1/admin/reconciliation/statement',[],adm)
check('POST','/api/v1/webhooks/paystack','/api/v1/webhooks/paystack',{"event":"x","data":{}},None,200,{"x-paystack-signature":"sandbox-webhook-secret"})
check('POST','/api/v1/auth/forgot-password','/api/v1/auth/forgot-password',{"email":email},expect=200)
check('POST','/api/v1/auth/reset-password','/api/v1/auth/reset-password',{"email":email,"code":code(email),"newPassword":"N3w!Passw0rd","confirmPassword":"N3w!Passw0rd"})
check('POST','/api/v1/auth/logout','/api/v1/auth/logout',{"refreshToken":t2['refreshToken']})
allops={(m.upper(),p) for p,v in spec['paths'].items() for m in v if m in('get','post','patch','delete','put')}
print("exercised",len(seen),"of",len(allops)); print("not exercised:",allops-set(seen))
print("\n".join(problems) or "NO PROBLEMS")
