package com.paysplit.admin;

import com.paysplit.allocation.SplitDtos.SplitRunView;
import com.paysplit.allocation.SplitRunRepository;
import com.paysplit.audit.AuditLog;
import com.paysplit.audit.AuditLogRepository;
import com.paysplit.audit.AuditService;
import com.paysplit.common.ApiException;
import com.paysplit.common.PageResponse;
import com.paysplit.kyc.KycRecord;
import com.paysplit.kyc.KycRepository;
import com.paysplit.ledger.JournalLineRepository;
import com.paysplit.payin.PayinService;
import com.paysplit.payment.PaymentProvider;
import com.paysplit.payment.SandboxPaymentProvider;
import com.paysplit.payout.PayoutController.PayoutView;
import com.paysplit.payout.PayoutRepository;
import com.paysplit.reconciliation.ExternalTransactionRequest;
import com.paysplit.reconciliation.Reconciliation;
import com.paysplit.reconciliation.ReconciliationRepository;
import com.paysplit.reconciliation.ReconciliationResult;
import com.paysplit.reconciliation.ReconciliationService;
import com.paysplit.security.CurrentUser;
import com.paysplit.user.ProfileDtos.ProfileView;
import com.paysplit.user.UserRepository;
import com.paysplit.virtualaccount.VirtualAccountRepository;
import com.paysplit.virtualaccount.VirtualAccountStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Admin-only (ROLE_ADMIN enforced in SecurityConfig). Visibility, test pay-ins, reconciliation and audit. */
@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Admin", description = "Admin visibility, sandbox test pay-ins, reconciliation and audit log (ROLE_ADMIN)")
public class AdminController {

    private final UserRepository users;
    private final KycRepository kyc;
    private final VirtualAccountRepository virtualAccounts;
    private final SplitRunRepository runs;
    private final PayoutRepository payouts;
    private final PayinService payins;
    private final PaymentProvider provider;
    private final ReconciliationService reconciliation;
    private final ReconciliationRepository reconciliations;
    private final JournalLineRepository lines;
    private final AuditLogRepository auditLogs;
    private final AuditService audit;

    public AdminController(UserRepository users, KycRepository kyc, VirtualAccountRepository virtualAccounts,
                           SplitRunRepository runs, PayoutRepository payouts, PayinService payins,
                           PaymentProvider provider, ReconciliationService reconciliation,
                           ReconciliationRepository reconciliations, JournalLineRepository lines,
                           AuditLogRepository auditLogs, AuditService audit) {
        this.users = users;
        this.kyc = kyc;
        this.virtualAccounts = virtualAccounts;
        this.runs = runs;
        this.payouts = payouts;
        this.payins = payins;
        this.provider = provider;
        this.reconciliation = reconciliation;
        this.reconciliations = reconciliations;
        this.lines = lines;
        this.auditLogs = auditLogs;
        this.audit = audit;
    }

    public record AdminUserView(ProfileView profile, String kycStatus, String salaryAccountStatus) {}

    @GetMapping("/users")
    @Operation(summary = "All users with verification and salary account status")
    public PageResponse<AdminUserView> users(@RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(users.findAll(PageRequest.of(Math.max(0, page), Math.clamp(size, 1, 100), Sort.by("id"))),
                u -> new AdminUserView(ProfileView.from(u),
                        kyc.findByUserId(u.getId()).map(k -> k.getStatus().name()).orElse("NOT_STARTED"),
                        virtualAccounts.findByUserId(u.getId()).map(v -> v.getStatus().name()).orElse("NOT_PROVISIONED")));
    }

    @GetMapping("/users/{userId}/splits")
    @Transactional(readOnly = true)
    @Operation(summary = "A user's split runs and outcomes")
    public PageResponse<SplitRunView> splits(@PathVariable Long userId, @RequestParam(defaultValue = "0") int page) {
        return PageResponse.of(runs.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(Math.max(0, page), 20)),
                SplitRunView::from);
    }

    @GetMapping("/users/{userId}/payouts")
    @Operation(summary = "A user's payouts")
    public List<PayoutView> payouts(@PathVariable Long userId) {
        return payouts.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, 100)).stream().map(PayoutView::from).toList();
    }

    public record TestPayinRequest(@NotNull @Positive @Max(100_000_000_000L) Long amount) {}

    /**
     * Test salary pay-in for a verified user (PRD: admin-initiated pay-ins for testing). With Paystack, the realistic
     * path is a transfer from Paystack's demo bank to the user's test virtual account, which arrives as a verified
     * webhook. This endpoint is the fallback when webhooks cannot reach a local machine; it is clearly labelled
     * ADMIN_TEST in the ledger, audit log and pay-in record.
     */
    @PostMapping("/users/{userId}/test-payin")
    @Operation(summary = "Simulate a salary pay-in into a verified user's salary account (sandbox/testing)")
    public TestPayinResult testPayin(@PathVariable Long userId, @Valid @RequestBody TestPayinRequest req) {
        KycRecord k = kyc.findByUserId(userId).filter(KycRecord::isApproved)
                .orElseThrow(() -> ApiException.unprocessable("KYC_REQUIRED", "User must be verified"));
        virtualAccounts.findByUserId(userId).filter(v -> v.getStatus() == VirtualAccountStatus.ACTIVE)
                .orElseThrow(() -> ApiException.unprocessable("NO_SALARY_ACCOUNT", "User has no active salary account"));
        String reference = "admintest-" + UUID.randomUUID();
        if (provider instanceof SandboxPaymentProvider sandbox) {
            sandbox.registerPayin(reference, req.amount());
        }
        payins.recordConfirmedPayin(k.getUserId(), provider.name(), reference, req.amount(),
                users.findById(userId).orElseThrow().getCurrency(), "ADMIN_TEST");
        audit.record(CurrentUser.id(), "ADMIN_TEST_PAYIN", "USER", userId, "amount=" + req.amount());
        return new TestPayinResult(reference, req.amount(), "RECORDED");
    }

    public record TestPayinResult(String reference, long amount, String status) {}

    public record ReconciliationRun(ReconciliationResult payouts, List<Reconciliation> ledgerImbalances) {}

    public record CurrencyBalance(String currency, long debits, long credits, boolean balanced) {}

    public record AccountTypeTotal(String type, long debits, long credits) {}

    public record TrialBalance(List<CurrencyBalance> byCurrency, List<AccountTypeTotal> byAccountType) {}

    @PostMapping("/reconciliation/run")
    @Operation(summary = "Run payout reconciliation against the provider and the ledger trial balance now")
    public ReconciliationRun runReconciliation() {
        ReconciliationResult r = reconciliation.sweepPayouts();
        List<Reconciliation> ledgerIssues = reconciliation.checkLedger();
        audit.record(CurrentUser.id(), "RECONCILIATION_RUN", null, null, null);
        return new ReconciliationRun(r, ledgerIssues);
    }

    @PostMapping("/reconciliation/statement")
    @Operation(summary = "Reconcile a provider statement (references, amounts, currency, status) against our records")
    public ReconciliationResult statement(@RequestBody List<@Valid ExternalTransactionRequest> lines) {
        if (lines.isEmpty() || lines.size() > 5000) {
            throw ApiException.badRequest("INVALID_STATEMENT", "Send between 1 and 5000 lines");
        }
        return reconciliation.reconcileStatement(lines);
    }

    @GetMapping("/reconciliation")
    @Operation(summary = "Reconciliation findings, newest first")
    public PageResponse<Reconciliation> findings(@RequestParam(defaultValue = "0") int page) {
        return PageResponse.of(reconciliations.findAllByOrderByReconciledAtDesc(PageRequest.of(Math.max(0, page), 50)), r -> r);
    }

    @GetMapping("/ledger/trial-balance")
    @Operation(summary = "Ledger health: debits must equal credits; totals per account type")
    public TrialBalance trialBalance() {
        return new TrialBalance(
                lines.trialBalance().stream().map(r -> new CurrencyBalance(r[0].toString(), ((Number) r[1]).longValue(),
                        ((Number) r[2]).longValue(), ((Number) r[1]).longValue() == ((Number) r[2]).longValue())).toList(),
                lines.totalsByType().stream().map(r -> new AccountTypeTotal(r[0].toString(), ((Number) r[1]).longValue(),
                        ((Number) r[2]).longValue())).toList());
    }

    @GetMapping("/audit-logs")
    @Operation(summary = "Audit log, newest first (optionally for one user)")
    public PageResponse<AuditLog> auditLogs(@RequestParam(required = false) Long userId,
                                            @RequestParam(defaultValue = "0") int page) {
        var pageable = PageRequest.of(Math.max(0, page), 50);
        return PageResponse.of(userId == null ? auditLogs.findAllByOrderByCreatedAtDesc(pageable)
                : auditLogs.findByActorUserIdOrderByCreatedAtDesc(userId, pageable), a -> a);
    }
}
