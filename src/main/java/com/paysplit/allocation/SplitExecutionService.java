package com.paysplit.allocation;

import com.paysplit.audit.AuditService;
import com.paysplit.beneficiary.Beneficiary;
import com.paysplit.beneficiary.BeneficiaryRepository;
import com.paysplit.common.ApiException;
import com.paysplit.common.MoneyFormat;
import com.paysplit.common.PayCycle;
import com.paysplit.kyc.EligibilityService;
import com.paysplit.ledger.LedgerAccount;
import com.paysplit.ledger.LedgerAccountRepository;
import com.paysplit.ledger.LedgerAccounts;
import com.paysplit.ledger.LedgerService;
import com.paysplit.ledger.Posting;
import com.paysplit.notification.NotificationService;
import com.paysplit.notification.NotificationType;
import com.paysplit.payin.PayinRepository;
import com.paysplit.payout.Payout;
import com.paysplit.payout.PayoutRepository;
import com.paysplit.payout.PayoutService;
import com.paysplit.splitrule.SplitRuleRepository;
import com.paysplit.splitrule.SplitRuleService;
import com.paysplit.splitrule.SplitRuleStatus;
import com.paysplit.transaction.Direction;
import com.paysplit.transaction.TransactionRecorder;
import com.paysplit.transaction.TransactionStatus;
import com.paysplit.transaction.TransactionType;
import com.paysplit.user.User;
import com.paysplit.user.UserRepository;
import com.paysplit.wallet.Wallet;
import com.paysplit.wallet.WalletRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Executes a user's split for the current pay cycle: plan with the pure engine, then post every movement to the
 * ledger and create payouts, all in ONE database transaction (all or nothing).
 *
 * <p>No double runs: the user's salary ledger account is locked first (SELECT ... FOR UPDATE), then we check for an
 * existing run for this cycle; the unique key (user_id, cycle_key) is the final backstop. Concurrent Run Now,
 * webhook and scheduler calls therefore produce exactly one run.
 */
@Service
public class SplitExecutionService {

    private final SplitRunRepository runs;
    private final SplitRuleRepository rules;
    private final PayinRepository payins;
    private final UserRepository users;
    private final WalletRepository wallets;
    private final BeneficiaryRepository beneficiaries;
    private final PayoutRepository payoutRepository;
    private final PayoutService payoutService;
    private final LedgerAccounts accounts;
    private final LedgerAccountRepository accountRepository;
    private final LedgerService ledger;
    private final TransactionRecorder recorder;
    private final EligibilityService eligibility;
    private final NotificationService notifications;
    private final AuditService audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public SplitExecutionService(SplitRunRepository runs, SplitRuleRepository rules, PayinRepository payins,
                                 UserRepository users, WalletRepository wallets, BeneficiaryRepository beneficiaries,
                                 PayoutRepository payoutRepository, PayoutService payoutService, LedgerAccounts accounts,
                                 LedgerAccountRepository accountRepository, LedgerService ledger,
                                 TransactionRecorder recorder, EligibilityService eligibility,
                                 NotificationService notifications, AuditService audit,
                                 ApplicationEventPublisher events, Clock clock) {
        this.runs = runs;
        this.rules = rules;
        this.payins = payins;
        this.users = users;
        this.wallets = wallets;
        this.beneficiaries = beneficiaries;
        this.payoutRepository = payoutRepository;
        this.payoutService = payoutService;
        this.accounts = accounts;
        this.accountRepository = accountRepository;
        this.ledger = ledger;
        this.recorder = recorder;
        this.eligibility = eligibility;
        this.notifications = notifications;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    public record SplitCompletedEvent(Long splitRunId) {}

    @Transactional
    public SplitRun runCurrentCycle(Long userId, SplitTrigger trigger) {
        User user = users.findById(userId).orElseThrow();
        eligibility.requireVerified(userId);
        Instant now = Instant.now(clock);
        String cycle = PayCycle.keyFor(now, ZoneId.of(user.getTimezone()));
        String currency = user.getCurrency();

        LedgerAccount salary = accounts.userSalary(userId, currency);
        accountRepository.lockById(salary.getId()).orElseThrow(); // serialises all runs for this user

        if (runs.existsByUserIdAndCycleKey(userId, cycle)) {
            throw ApiException.conflict("SPLIT_ALREADY_RAN", "Your salary for " + cycle + " has already been split");
        }
        long income = payins.totalForCycle(userId, cycle);
        if (income == 0) {
            throw ApiException.unprocessable("NO_SALARY_THIS_CYCLE", "No salary has arrived for " + cycle + " yet");
        }
        var active = rules.findByUserIdAndStatus(userId, SplitRuleStatus.ACTIVE);
        if (active.isEmpty()) {
            throw ApiException.unprocessable("NO_ACTIVE_RULES", "Activate at least one split rule first");
        }
        long available = Math.min(income, ledger.balance(salary));

        AllocationResult plan = AllocationEngine.allocate(income, available, SplitRuleService.toInputs(active));
        SplitRun run = runs.saveAndFlush(new SplitRun(userId, cycle, trigger, currency, income, available, now));

        // Tiered limits apply to money leaving PaySplit (beneficiary transfers).
        long singleLimit = eligibility.singleTransferLimit(userId);
        long dailyRemaining = eligibility.dailyOutflowLimit(userId)
                - payoutRepository.outflowSince(userId, now.minus(1, ChronoUnit.DAYS));

        long allocated = 0;
        boolean partial = false;
        for (AllocationItem item : plan.allocations()) {
            AllocationOutcome outcome = item.outcome();
            long amount = item.allocatedAmount();
            if (outcome == AllocationOutcome.ALLOCATED && "BENEFICIARY".equals(item.destinationType())
                    && (amount > singleLimit || amount > dailyRemaining)) {
                outcome = AllocationOutcome.LIMIT_EXCEEDED;
                amount = 0;
            }
            SplitRunItem runItem = new SplitRunItem(item, outcome, amount);
            run.addItem(runItem);
            if (outcome != AllocationOutcome.ALLOCATED) {
                partial |= outcome != AllocationOutcome.ZERO_AMOUNT;
                continue;
            }
            allocated += amount;
            if ("WALLET".equals(item.destinationType())) {
                Wallet w = wallets.findById(item.destinationId()).orElseThrow();
                String ref = "SPLIT-" + run.getId() + "-W" + w.getId();
                ledger.post(ref, "Split to wallet " + w.getName(), currency, userId, List.of(
                        Posting.debit(salary, amount), Posting.credit(accounts.wallet(userId, w.getId(), currency), amount)));
                recorder.record(userId, TransactionType.WALLET_ALLOCATION, Direction.INTERNAL, amount, currency,
                        TransactionStatus.SUCCESS, ref, "Saved to " + w.getName(), w.getName(), w.getId(), null, null, run.getId());
            } else {
                Beneficiary b = beneficiaries.findById(item.destinationId()).orElseThrow();
                Payout payout = payoutService.createForSplit(userId, run.getId(), b, amount, currency);
                runItem.setPayoutId(payout.getId());
                dailyRemaining -= amount;
            }
        }
        run.complete(allocated, available - allocated, partial, now);
        audit.record(userId, "SPLIT_EXECUTED", "SPLIT_RUN", run.getId(),
                trigger + " cycle=" + cycle + " allocated=" + allocated + " partial=" + partial);
        notifyOutcome(run, partial);
        events.publishEvent(new SplitCompletedEvent(run.getId()));
        return run;
    }

    private void notifyOutcome(SplitRun run, boolean partial) {
        String summary = MoneyFormat.format(run.getAllocatedAmount(), run.getCurrency()) + " of "
                + MoneyFormat.format(run.getIncomeAmount(), run.getCurrency()) + " was split. "
                + MoneyFormat.format(run.getRemainderAmount(), run.getCurrency()) + " remains in your salary account.";
        if (partial) {
            notifications.notify(run.getUserId(), NotificationType.SPLIT_PARTIAL, "Salary partly split",
                    summary + " Some rules were skipped because there was not enough money or a limit was reached.", true);
            notifications.notify(run.getUserId(), NotificationType.INSUFFICIENT_FUNDS, "Insufficient funds for some rules",
                    "Review your rules or expected salary so every rule can be funded next month.", false);
        } else {
            notifications.notify(run.getUserId(), NotificationType.SPLIT_EXECUTED, "Salary split completed", summary, true);
        }
    }
}
