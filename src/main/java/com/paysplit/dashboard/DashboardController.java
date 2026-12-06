package com.paysplit.dashboard;

import com.paysplit.allocation.SplitDtos.SplitRunView;
import com.paysplit.allocation.SplitRunRepository;
import com.paysplit.common.PayCycle;
import com.paysplit.kyc.EligibilityService;
import com.paysplit.kyc.KycRecord;
import com.paysplit.kyc.KycRepository;
import com.paysplit.kyc.KycStatus;
import com.paysplit.ledger.LedgerAccounts;
import com.paysplit.ledger.LedgerService;
import com.paysplit.notification.NotificationRepository;
import com.paysplit.payin.PayinRepository;
import com.paysplit.security.CurrentUser;
import com.paysplit.splitrule.SplitRuleRepository;
import com.paysplit.splitrule.SplitRuleStatus;
import com.paysplit.transaction.TransactionRepository;
import com.paysplit.transaction.TransactionView;
import com.paysplit.user.User;
import com.paysplit.user.UserRepository;
import com.paysplit.virtualaccount.VirtualAccountRepository;
import com.paysplit.wallet.WalletRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboard", description = "Everything the home screen needs in one call")
public class DashboardController {

    private final UserRepository users;
    private final KycRepository kyc;
    private final EligibilityService eligibility;
    private final VirtualAccountRepository virtualAccounts;
    private final WalletRepository wallets;
    private final SplitRuleRepository rules;
    private final SplitRunRepository runs;
    private final PayinRepository payins;
    private final TransactionRepository transactions;
    private final NotificationRepository notifications;
    private final LedgerAccounts accounts;
    private final LedgerService ledger;
    private final Clock clock;

    public DashboardController(UserRepository users, KycRepository kyc, EligibilityService eligibility,
                               VirtualAccountRepository virtualAccounts, WalletRepository wallets,
                               SplitRuleRepository rules, SplitRunRepository runs, PayinRepository payins,
                               TransactionRepository transactions, NotificationRepository notifications,
                               LedgerAccounts accounts, LedgerService ledger, Clock clock) {
        this.users = users;
        this.kyc = kyc;
        this.eligibility = eligibility;
        this.virtualAccounts = virtualAccounts;
        this.wallets = wallets;
        this.rules = rules;
        this.runs = runs;
        this.payins = payins;
        this.transactions = transactions;
        this.notifications = notifications;
        this.accounts = accounts;
        this.ledger = ledger;
        this.clock = clock;
    }

    public record WalletSummary(Long id, String name, long balance, Long targetAmount) {}

    public record Dashboard(String firstName, String currency, KycStatus verificationStatus, String tier,
                            List<String> onboardingSteps, String salaryAccountStatus, long salaryBalance,
                            long walletsBalance, List<WalletSummary> wallets, long salaryReceivedThisCycle,
                            String currentCycle, boolean splitDoneThisCycle, LocalDate nextExpectedSalaryDate,
                            long activeRules, SplitRunView lastSplit, List<TransactionView> recentActivity,
                            long unreadNotifications) {}

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "Balances, verification status, next split, recent activity")
    public Dashboard get() {
        User u = users.findById(CurrentUser.id()).orElseThrow();
        Long id = u.getId();
        KycStatus kycStatus = kyc.findByUserId(id).map(KycRecord::getStatus).orElse(KycStatus.NOT_STARTED);
        String cycle = PayCycle.keyFor(Instant.now(clock), ZoneId.of(u.getTimezone()));

        List<WalletSummary> ws = wallets.findByUserIdAndActiveTrueOrderByCreatedAtAsc(id).stream()
                .map(w -> new WalletSummary(w.getId(), w.getName(),
                        ledger.balance(accounts.wallet(id, w.getId(), w.getCurrency())), w.getTargetAmount()))
                .toList();

        List<String> steps = new ArrayList<>();
        if (u.getCountry() == null || u.getPhone() == null) steps.add("Add your country and phone number");
        if (kycStatus != KycStatus.APPROVED) steps.add("Verify your identity (BVN or NIN + selfie)");
        if (u.getSalaryDay() == null) steps.add("Set the day your salary usually arrives");
        if (ws.isEmpty()) steps.add("Create a savings wallet");
        long active = rules.countByUserIdAndStatus(id, SplitRuleStatus.ACTIVE);
        if (active == 0) steps.add("Create and activate your split rules");

        return new Dashboard(u.getFirstName(), u.getCurrency(), kycStatus, eligibility.tier(id).name(), steps,
                virtualAccounts.findByUserId(id).map(v -> v.getStatus().name()).orElse("NOT_PROVISIONED"),
                ledger.balance(accounts.userSalary(id, u.getCurrency())),
                ws.stream().mapToLong(WalletSummary::balance).sum(), ws,
                payins.totalForCycle(id, cycle), cycle, runs.existsByUserIdAndCycleKey(id, cycle),
                SalaryAccountController.nextSalaryDate(u, clock), active,
                runs.findFirstByUserIdOrderByCreatedAtDesc(id).map(SplitRunView::from).orElse(null),
                transactions.findByUserIdOrderByCreatedAtDesc(id, PageRequest.of(0, 5)).stream().map(TransactionView::from).toList(),
                notifications.countByUserIdAndReadAtIsNull(id));
    }
}
