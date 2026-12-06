package com.paysplit.flow;

import com.paysplit.ledger.LedgerAccountType;
import com.paysplit.ledger.LedgerAccounts;
import com.paysplit.ledger.LedgerService;
import com.paysplit.ledger.Posting;
import com.paysplit.notification.email.EmailSender;
import com.paysplit.payment.SandboxPaymentProvider;
import com.paysplit.payout.PayoutService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * End-to-end tests through the real HTTP API, the real services and the real database schema (Flyway), with the
 * sandbox payment and KYC adapters. Each test creates its own users, so tests do not depend on each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaySplitFlowTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PASS = "Str0ng!Pass";
    private static final AtomicLong NIN = new AtomicLong(70_000_000_000L + (System.nanoTime() % 1_000_000_000L));

    /** Captures outgoing emails so the test can read the verification code, like a user reading their inbox. */
    @TestConfiguration
    static class CapturingEmail {
        static final Map<String, String> LAST_BODY = new ConcurrentHashMap<>();

        @Bean
        @Primary
        EmailSender capturingEmailSender() {
            return (to, subject, body) -> LAST_BODY.put(to, body);
        }
    }

    @Autowired MockMvc mvc;
    @Autowired SandboxPaymentProvider sandbox;
    @Autowired LedgerService ledger;
    @Autowired LedgerAccounts ledgerAccounts;
    @Autowired PayoutService payoutService;
    @Autowired PlatformTransactionManager txManager;

    // ---------------------------------------------------------------- tests

    @Test
    void salaryArrives_splitRunsOnce_ledgerBalances() throws Exception {
        User u = verifiedUserWithSalaryAccount();
        long tithe = createWallet(u, "Tithe");
        long save = createWallet(u, "Savings");
        long mum = createBeneficiary(u, "1000000001");
        createRule(u, "Tithe", "PERCENTAGE", 1000, "walletId", tithe, 1);
        createRule(u, "Mum", "FIXED", 10_000_000, "beneficiaryId", mum, 2);
        createRule(u, "Save", "FIXED", 20_000_000, "walletId", save, 3);

        sendSalaryWebhook(u, 60_000_000);

        JsonNode dash = waitFor(() -> body(call(get("/api/v1/dashboard"), u)),
                d -> d.path("lastSplit").path("status").asString("").equals("COMPLETED"));
        assertThat(dash.path("salaryBalance").asLong()).isEqualTo(24_000_000);
        assertThat(dash.path("walletsBalance").asLong()).isEqualTo(26_000_000);

        // the beneficiary transfer settles
        payoutService.dispatchDue();
        JsonNode payouts = waitFor(() -> body(call(get("/api/v1/payouts"), u)),
                p -> p.size() == 1 && p.get(0).path("status").asString().equals("SUCCESS"));
        assertThat(payouts.get(0).path("amount").asLong()).isEqualTo(10_000_000);

        // a second run in the same month is refused
        assertThat(call(post("/api/v1/splits/run-now"), u).getResponse().getStatus()).isEqualTo(409);

        JsonNode tb = body(call(get("/api/v1/admin/ledger/trial-balance"), admin()));
        tb.path("byCurrency").forEach(c -> assertThat(c.path("balanced").asBoolean()).isTrue());
    }

    @Test
    void duplicateWebhook_creditsOnce_andBadSignatureIsRejected() throws Exception {
        User u = verifiedUserWithSalaryAccount();
        String ref = "dup-" + UUID.randomUUID();
        sandbox.registerPayin(ref, 5_000_000);
        String body = chargeSuccess(u, ref, 5_000_000);

        assertThat(webhook(body, SandboxPaymentProvider.WEBHOOK_SECRET).path("status").asString()).isEqualTo("PROCESSED");
        assertThat(webhook(body, SandboxPaymentProvider.WEBHOOK_SECRET).path("status").asString()).isEqualTo("DUPLICATE");
        // same reference, different JSON (e.g. Paystack re-sends with a new field): still credited only once
        assertThat(webhook(body.replace("}}", ",\"retry\":1}}"), SandboxPaymentProvider.WEBHOOK_SECRET)
                .path("status").asString()).isEqualTo("DUPLICATE");

        assertThat(mvc.perform(post("/api/v1/webhooks/paystack").contentType(MediaType.APPLICATION_JSON)
                .header("x-paystack-signature", "forged").content(body)).andReturn().getResponse().getStatus()).isEqualTo(401);

        assertThat(body(call(get("/api/v1/dashboard"), u)).path("salaryBalance").asLong()).isEqualTo(5_000_000);
    }

    @Test
    void webhookWithWrongAmountIsNotCredited() throws Exception {
        User u = verifiedUserWithSalaryAccount();
        String ref = "tamper-" + UUID.randomUUID();
        sandbox.registerPayin(ref, 1_000);               // the provider says ₦10
        String forged = chargeSuccess(u, ref, 900_000_000); // the webhook claims ₦9,000,000
        assertThat(webhook(forged, SandboxPaymentProvider.WEBHOOK_SECRET).path("status").asString()).isEqualTo("REJECTED");
        assertThat(body(call(get("/api/v1/dashboard"), u)).path("salaryBalance").asLong()).isZero();
    }

    @Test
    void concurrentRunNow_producesExactlyOneSplit() throws Exception {
        User u = verifiedUserWithSalaryAccount();
        sendSalaryWebhook(u, 10_000_000); // no rules yet, so the automatic split does nothing
        Thread.sleep(500);
        long w = createWallet(u, "Savings");
        createRule(u, "Save", "FIXED", 3_000_000, "walletId", w, 1);

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new java.util.ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return call(post("/api/v1/splits/run-now"), u).getResponse().getStatus();
            }));
        }
        start.countDown();
        int ok = 0, conflict = 0;
        for (Future<Integer> f : results) {
            int s = f.get();
            if (s / 100 == 2) ok++;
            else if (s == 409) conflict++;
        }
        pool.shutdown();
        assertThat(ok).isEqualTo(1);
        assertThat(conflict).isEqualTo(threads - 1);
        JsonNode dash = body(call(get("/api/v1/dashboard"), u));
        assertThat(dash.path("walletsBalance").asLong()).isEqualTo(3_000_000);
        assertThat(dash.path("salaryBalance").asLong()).isEqualTo(7_000_000);
    }

    @Test
    void failedTransferReturnsMoney_reversalReturnsMoney() throws Exception {
        User u = verifiedUserWithSalaryAccount();
        long bad = createBeneficiary(u, "2000009999");  // sandbox: accounts ending 9999 are refused by the bank
        long good = createBeneficiary(u, "2000000002");
        createRule(u, "Bad", "FIXED", 1_000_000, "beneficiaryId", bad, 1);
        createRule(u, "Good", "FIXED", 2_000_000, "beneficiaryId", good, 2);
        sendSalaryWebhook(u, 10_000_000);

        waitFor(() -> body(call(get("/api/v1/payouts"), u)), p -> p.size() == 2);
        payoutService.dispatchDue();
        JsonNode payouts = waitFor(() -> body(call(get("/api/v1/payouts"), u)), p -> statuses(p).containsAll(List.of("FAILED", "SUCCESS")));
        // failed 1,000,000 came back: 10,000,000 - 2,000,000 sent
        assertThat(body(call(get("/api/v1/dashboard"), u)).path("salaryBalance").asLong()).isEqualTo(8_000_000);

        String successRef = null;
        for (JsonNode p : payouts) if (p.path("status").asString().equals("SUCCESS")) successRef = p.path("reference").asString();
        String reversed = "{\"event\":\"transfer.reversed\",\"data\":{\"reference\":\"" + successRef + "\"}}";
        assertThat(webhook(reversed, SandboxPaymentProvider.WEBHOOK_SECRET).path("status").asString()).isEqualTo("PROCESSED");
        assertThat(webhook(reversed, SandboxPaymentProvider.WEBHOOK_SECRET).path("status").asString()).isEqualTo("DUPLICATE");
        assertThat(body(call(get("/api/v1/dashboard"), u)).path("salaryBalance").asLong()).isEqualTo(10_000_000);
    }

    @Test
    void usersCannotSeeEachOthersData() throws Exception {
        User a = verifiedUser();
        User b = verifiedUser();
        long wallet = createWallet(a, "Private");
        assertThat(call(get("/api/v1/wallets/" + wallet), a).getResponse().getStatus()).isEqualTo(200);
        assertThat(call(get("/api/v1/wallets/" + wallet), b).getResponse().getStatus()).isEqualTo(404);
        assertThat(mvc.perform(get("/api/v1/wallets")).andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(call(get("/api/v1/admin/users"), a).getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void unverifiedEmailCannotLogIn_andUnverifiedKycCannotActivateRules() throws Exception {
        String email = "new." + UUID.randomUUID() + "@example.com";
        register(email);
        MvcResult login = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email, "password", PASS)))).andReturn();
        assertThat(login.getResponse().getStatus()).isEqualTo(403);

        User u = verifiedUser(); // email verified, no KYC
        long w = createWallet(u, "Save");
        MvcResult r = call(post("/api/v1/split-rules").content(json(Map.of("name", "Save", "type", "FIXED",
                "amount", 100, "walletId", w, "priority", 1, "activate", true))), u);
        assertThat(r.getResponse().getStatus()).isIn(403, 422);
    }

    @Test
    void ledgerRejectsUnbalancedEntriesAndReusedReferencesWithDifferentAmounts() {
        TransactionTemplate tx = new TransactionTemplate(txManager);
        var cash = ledgerAccounts.providerCash("NGN");
        var transit = ledgerAccounts.payoutsInTransit("NGN");
        String ref = "TEST-" + UUID.randomUUID();

        tx.executeWithoutResult(s -> ledger.post(ref, "test", "NGN", null,
                List.of(Posting.debit(cash, 100), Posting.credit(transit, 100))));
        // same reference, same payload: idempotent no-op
        tx.executeWithoutResult(s -> ledger.post(ref, "test", "NGN", null,
                List.of(Posting.debit(cash, 100), Posting.credit(transit, 100))));
        // same reference, different amount: refused
        assertThatThrownBy(() -> tx.executeWithoutResult(s -> ledger.post(ref, "test", "NGN", null,
                List.of(Posting.debit(cash, 999), Posting.credit(transit, 999)))))
                .hasMessageContaining("already used");
        assertThatThrownBy(() -> tx.executeWithoutResult(s -> ledger.post("TEST-" + UUID.randomUUID(), "x", "NGN", null,
                List.of(Posting.debit(cash, 100), Posting.credit(transit, 99)))))
                .hasMessageContaining("Unbalanced");
        assertThat(cash.getType()).isEqualTo(LedgerAccountType.PROVIDER_CASH);
    }

    @Test
    void ledgerNeverLetsAUserWalletGoNegative() throws Exception {
        User u = verifiedUserWithSalaryAccount();
        long w = createWallet(u, "Empty");
        MvcResult r = call(post("/api/v1/wallets/" + w + "/withdraw").header("Idempotency-Key", UUID.randomUUID().toString())
                .content(json(Map.of("amount", 500))), u);
        assertThat(r.getResponse().getStatus()).isEqualTo(422);
    }

    // ---------------------------------------------------------------- helpers

    record User(long id, String token, String email) {}

    private User verifiedUser() throws Exception {
        String email = "u." + UUID.randomUUID() + "@example.com";
        register(email);
        String code = waitForCode(email);
        assertThat(mvc.perform(post("/api/v1/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email, "code", code)))).andReturn().getResponse().getStatus()).isLessThan(300);
        String token = login(email, PASS);
        User tmp = new User(0, token, email);
        long id = body(call(get("/api/v1/me"), tmp)).path("id").asLong();
        return new User(id, token, email);
    }

    private User verifiedUserWithSalaryAccount() throws Exception {
        User u = verifiedUser();
        call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/v1/me")
                .content(json(Map.of("country", "NG", "phone", "08012345678", "salaryDay", 25))), u);
        String nin = String.valueOf(NIN.incrementAndGet());
        assertThat(call(post("/api/v1/kyc/identity").content(json(Map.of("idType", "NIN", "idNumber", nin))), u)
                .getResponse().getStatus()).isLessThan(300);
        assertThat(body(call(post("/api/v1/kyc/liveness").content(json(Map.of("idNumber", nin, "selfieImage", "aGVsbG8="))), u))
                .path("status").asString()).isEqualTo("APPROVED");
        // the salary account is opened asynchronously after KYC approval
        waitFor(() -> body(call(get("/api/v1/salary-account"), u)), a -> a.path("status").asString("").equals("ACTIVE"));
        return u;
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(json(Map.of(
                "firstName", "Ada", "lastName", "Obi", "email", email, "password", PASS, "confirmPassword", PASS))));
    }

    private String login(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email, "password", password)))).andReturn();
        return JSON.readTree(r.getResponse().getContentAsString()).path("accessToken").asString();
    }

    private User admin() throws Exception {
        return new User(0, login("admin@paysplit.test", "Admin#12345"), "admin@paysplit.test");
    }

    private String waitForCode(String email) throws Exception {
        Pattern p = Pattern.compile("(\\d{6})");
        for (int i = 0; i < 100; i++) {
            String b = CapturingEmail.LAST_BODY.get(email);
            if (b != null) {
                Matcher m = p.matcher(b);
                if (m.find()) return m.group(1);
            }
            Thread.sleep(50);
        }
        throw new AssertionError("No verification email for " + email);
    }

    private long createWallet(User u, String name) throws Exception {
        return body(call(post("/api/v1/wallets").content(json(Map.of("name", name, "category", "SAVINGS"))), u)).path("id").asLong();
    }

    private long createBeneficiary(User u, String account) throws Exception {
        return body(call(post("/api/v1/beneficiaries").content(json(Map.of("name", "Ben " + account, "category", "FAMILY",
                "bankName", "Zenith Bank", "bankCode", "057", "accountNumber", account))), u)).path("id").asLong();
    }

    private void createRule(User u, String name, String type, long amount, String destKey, long destId, int priority) throws Exception {
        MvcResult r = call(post("/api/v1/split-rules").content(json(Map.of("name", name, "type", type, "amount", amount,
                destKey, destId, "priority", priority, "activate", true))), u);
        assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isLessThan(300);
    }

    private void sendSalaryWebhook(User u, long amount) throws Exception {
        String ref = "sal-" + UUID.randomUUID();
        sandbox.registerPayin(ref, amount);
        assertThat(webhook(chargeSuccess(u, ref, amount), SandboxPaymentProvider.WEBHOOK_SECRET).path("status").asString())
                .isEqualTo("PROCESSED");
    }

    private static String chargeSuccess(User u, String ref, long amount) {
        return "{\"event\":\"charge.success\",\"data\":{\"reference\":\"" + ref + "\",\"customer_code\":\"CUS_sandbox_"
                + u.id() + "\",\"amount\":" + amount + ",\"currency\":\"NGN\"}}";
    }

    private JsonNode webhook(String body, String signature) throws Exception {
        MvcResult r = mvc.perform(post("/api/v1/webhooks/paystack").contentType(MediaType.APPLICATION_JSON)
                .header("x-paystack-signature", signature).content(body)).andReturn();
        return JSON.readTree(r.getResponse().getContentAsString());
    }

    private MvcResult call(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req, User u) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + u.token()).contentType(MediaType.APPLICATION_JSON)).andReturn();
    }

    private static JsonNode body(MvcResult r) throws Exception {
        String s = r.getResponse().getContentAsString();
        return s.isBlank() ? JSON.createObjectNode() : JSON.readTree(s);
    }

    private static String json(Map<String, ?> m) {
        return JSON.writeValueAsString(m);
    }

    private static List<String> statuses(JsonNode payouts) {
        List<String> out = new java.util.ArrayList<>();
        payouts.forEach(p -> out.add(p.path("status").asString()));
        return out;
    }

    interface Check<T> { T get() throws Exception; }

    private static JsonNode waitFor(Check<JsonNode> supplier, java.util.function.Predicate<JsonNode> done) throws Exception {
        JsonNode last = null;
        for (int i = 0; i < 100; i++) {
            last = supplier.get();
            if (done.test(last)) return last;
            Thread.sleep(100);
        }
        throw new AssertionError("Condition not met; last value: " + last);
    }
}
