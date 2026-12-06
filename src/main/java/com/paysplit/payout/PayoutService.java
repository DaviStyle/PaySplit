package com.paysplit.payout;

import com.paysplit.audit.AuditService;
import com.paysplit.beneficiary.Beneficiary;
import com.paysplit.beneficiary.BeneficiaryRepository;
import com.paysplit.common.MoneyFormat;
import com.paysplit.config.PaySplitProperties;
import com.paysplit.ledger.LedgerAccounts;
import com.paysplit.ledger.LedgerService;
import com.paysplit.ledger.Posting;
import com.paysplit.notification.NotificationService;
import com.paysplit.notification.NotificationType;
import com.paysplit.payment.PaymentProvider;
import com.paysplit.payment.PaymentProvider.TransferResult;
import com.paysplit.payment.PaymentProvider.TransferState;
import com.paysplit.transaction.Direction;
import com.paysplit.transaction.TransactionRecorder;
import com.paysplit.transaction.TransactionStatus;
import com.paysplit.transaction.TransactionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Sends beneficiary transfers and applies provider outcomes. The rules that make double payment impossible:
 * <ol>
 *   <li>Each payout has one deterministic reference, sent on every attempt; the provider rejects duplicates.</li>
 *   <li>A payout is claimed with an atomic UPDATE before sending, so only one worker sends it at a time.</li>
 *   <li>Outcomes are applied under a row lock and only along allowed transitions, so duplicate or out-of-order
 *       webhooks change nothing.</li>
 *   <li>Each ledger effect has its own unique reference (HOLD, SETTLE, RELEASE, REVERSAL) and can post only once.</li>
 * </ol>
 */
@Service
public class PayoutService {

    private static final Logger log = LoggerFactory.getLogger(PayoutService.class);

    private final PayoutRepository payouts;
    private final BeneficiaryRepository beneficiaries;
    private final PaymentProvider provider;
    private final LedgerAccounts accounts;
    private final LedgerService ledger;
    private final TransactionRecorder recorder;
    private final NotificationService notifications;
    private final AuditService audit;
    private final PaySplitProperties props;
    private final TransactionTemplate tx;
    private final Clock clock;

    public PayoutService(PayoutRepository payouts, BeneficiaryRepository beneficiaries, PaymentProvider provider,
                         LedgerAccounts accounts, LedgerService ledger, TransactionRecorder recorder,
                         NotificationService notifications, AuditService audit, PaySplitProperties props,
                         PlatformTransactionManager txManager, Clock clock) {
        this.payouts = payouts;
        this.beneficiaries = beneficiaries;
        this.provider = provider;
        this.accounts = accounts;
        this.ledger = ledger;
        this.recorder = recorder;
        this.notifications = notifications;
        this.audit = audit;
        this.props = props;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    /** Deterministic: one payout per beneficiary per split run, so a re-created payout gets the same reference. */
    public static String referenceFor(Long splitRunId, Long beneficiaryId) {
        return String.format("pspl-r%08d-b%08d", splitRunId, beneficiaryId);
    }

    /** Creates the payout and reserves the money (salary -> in transit) inside the split's transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Payout createForSplit(Long userId, Long splitRunId, Beneficiary beneficiary, long amount, String currency) {
        String reference = referenceFor(splitRunId, beneficiary.getId());
        Payout payout = payouts.save(new Payout(userId, splitRunId, beneficiary.getId(), amount, currency, reference,
                Instant.now(clock)));
        ledger.post(reference + "-HOLD", "Reserve transfer to " + beneficiary.getName(), currency, userId, List.of(
                Posting.debit(accounts.userSalary(userId, currency), amount),
                Posting.credit(accounts.payoutsInTransit(currency), amount)));
        recorder.record(userId, TransactionType.BENEFICIARY_TRANSFER, Direction.OUT, amount, currency,
                TransactionStatus.PENDING, reference, "Transfer to " + beneficiary.getName(), beneficiary.getName(),
                null, beneficiary.getId(), payout.getId(), splitRunId);
        return payout;
    }

    /** Scheduler entry point: sends every payout that is due. */
    public int dispatchDue() {
        List<Long> due = payouts.findDueIds(Instant.now(clock), PageRequest.of(0, 50));
        due.forEach(this::dispatch);
        return due.size();
    }

    /** Sends one payout. The provider call happens OUTSIDE any database transaction. */
    public void dispatch(Long payoutId) {
        Integer claimed = tx.execute(s -> payouts.claim(payoutId, Instant.now(clock)));
        if (claimed == null || claimed == 0) {
            return; // someone else has it, or it is not due
        }
        Payout p = payouts.findById(payoutId).orElseThrow();
        Beneficiary b = beneficiaries.findById(p.getBeneficiaryId()).orElseThrow();
        TransferResult result;
        try {
            result = provider.initiateTransfer(new PaymentProvider.TransferCommand(p.getReference(), p.getAmount(),
                    p.getCurrency(), b.getRecipientCode(), "PaySplit salary split"));
        } catch (Exception e) {
            log.warn("Transfer {} threw {}", p.getReference(), e.getClass().getSimpleName());
            result = new TransferResult(TransferState.PENDING, true, null, "Unexpected error: " + e.getClass().getSimpleName());
        }
        TransferResult r = result;
        tx.executeWithoutResult(s -> applyDispatchResult(payoutId, r));
    }

    private void applyDispatchResult(Long payoutId, TransferResult r) {
        Payout p = payouts.lockById(payoutId).orElseThrow();
        if (p.getStatus() != PayoutStatus.PROCESSING) {
            return; // a webhook already settled it while we were waiting for the HTTP response
        }
        p.providerCode(r.providerCode());
        Instant now = Instant.now(clock);
        switch (r.state()) {
            case SUCCESS -> settle(p, now);
            case FAILED -> fail(p, r.message(), now);
            case REVERSED -> fail(p, r.message(), now);
            case PENDING, NOT_FOUND -> {
                if (r.retryable()) {
                    if (p.getAttempts() >= props.payouts().maxAttempts()) {
                        // Out of attempts but outcome unknown: do NOT release money. Reconciliation asks the provider.
                        p.transition(PayoutStatus.PROCESSING, "Max attempts reached; awaiting reconciliation: " + r.message(), now);
                    } else {
                        Duration backoff = Duration.ofSeconds((long) (30 * Math.pow(2, p.getAttempts() - 1)));
                        p.scheduleRetry(now.plus(backoff), r.message(), now);
                        recorder.updatePayoutStatus(p.getId(), TransactionStatus.RETRYING);
                        if (p.getAttempts() == 1) {
                            notifications.notify(p.getUserId(), NotificationType.TRANSFER_RETRYING, "Transfer delayed",
                                    "A transfer of " + MoneyFormat.format(p.getAmount(), p.getCurrency())
                                            + " is delayed by the bank. We are retrying automatically.", true);
                        }
                    }
                }
                // not retryable + PENDING: provider accepted it; wait for the webhook (status stays PROCESSING)
            }
        }
    }

    /** Applies the provider's authoritative state (webhook or reconciliation). Idempotent. */
    @Transactional
    public boolean applyProviderState(String reference, TransferState state, String reason) {
        Payout p = payouts.findByReference(reference).flatMap(x -> payouts.lockById(x.getId())).orElse(null);
        if (p == null) {
            return false;
        }
        Instant now = Instant.now(clock);
        switch (state) {
            case SUCCESS -> {
                if (p.getStatus() == PayoutStatus.PENDING || p.getStatus() == PayoutStatus.PROCESSING
                        || p.getStatus() == PayoutStatus.RETRYING) {
                    settle(p, now);
                }
            }
            case FAILED -> {
                if (p.getStatus() == PayoutStatus.PROCESSING || p.getStatus() == PayoutStatus.RETRYING
                        || p.getStatus() == PayoutStatus.PENDING) {
                    fail(p, reason, now);
                }
            }
            case REVERSED -> {
                if (p.getStatus() == PayoutStatus.SUCCESS) {
                    reverseAfterSuccess(p, reason, now);
                } else if (!p.getStatus().isTerminal()) {
                    fail(p, reason, now);
                }
            }
            default -> {
            }
        }
        return true;
    }

    private void settle(Payout p, Instant now) {
        ledger.post(p.getReference() + "-SETTLE", "Transfer completed", p.getCurrency(), p.getUserId(), List.of(
                Posting.debit(accounts.payoutsInTransit(p.getCurrency()), p.getAmount()),
                Posting.credit(accounts.providerCash(p.getCurrency()), p.getAmount())));
        p.transition(PayoutStatus.SUCCESS, null, now);
        recorder.updatePayoutStatus(p.getId(), TransactionStatus.SUCCESS);
        audit.record(p.getUserId(), "PAYOUT_SUCCEEDED", "PAYOUT", p.getId(), p.getReference());
        String name = beneficiaries.findById(p.getBeneficiaryId()).map(Beneficiary::getName).orElse("beneficiary");
        notifications.notify(p.getUserId(), NotificationType.TRANSFER_SUCCEEDED, "Receipt: transfer to " + name,
                MoneyFormat.format(p.getAmount(), p.getCurrency()) + " was sent to " + name + ". Reference: "
                        + p.getReference() + ". Download the receipt from your transaction history.", true);
    }

    private void fail(Payout p, String reason, Instant now) {
        ledger.post(p.getReference() + "-RELEASE", "Transfer failed, money returned", p.getCurrency(), p.getUserId(), List.of(
                Posting.debit(accounts.payoutsInTransit(p.getCurrency()), p.getAmount()),
                Posting.credit(accounts.userSalary(p.getUserId(), p.getCurrency()), p.getAmount())));
        p.transition(PayoutStatus.FAILED, reason == null ? "Transfer failed" : reason, now);
        recorder.updatePayoutStatus(p.getId(), TransactionStatus.FAILED);
        audit.record(p.getUserId(), "PAYOUT_FAILED", "PAYOUT", p.getId(), p.getReference());
        notifications.notify(p.getUserId(), NotificationType.TRANSFER_FAILED, "Transfer failed",
                "A transfer of " + MoneyFormat.format(p.getAmount(), p.getCurrency())
                        + " failed and the money is back in your salary account. Reason: "
                        + (reason == null ? "declined by the bank" : reason), true);
    }

    private void reverseAfterSuccess(Payout p, String reason, Instant now) {
        ledger.post(p.getReference() + "-REVERSAL", "Transfer reversed by bank", p.getCurrency(), p.getUserId(), List.of(
                Posting.debit(accounts.providerCash(p.getCurrency()), p.getAmount()),
                Posting.credit(accounts.userSalary(p.getUserId(), p.getCurrency()), p.getAmount())));
        p.transition(PayoutStatus.REVERSED, reason, now);
        recorder.updatePayoutStatus(p.getId(), TransactionStatus.REVERSED);
        audit.record(p.getUserId(), "PAYOUT_REVERSED", "PAYOUT", p.getId(), p.getReference());
        notifications.notify(p.getUserId(), NotificationType.TRANSFER_FAILED, "Transfer reversed",
                "A transfer of " + MoneyFormat.format(p.getAmount(), p.getCurrency())
                        + " was reversed by the bank and returned to your salary account.", true);
    }

    /** Used by reconciliation: an attempt that the provider never received can be safely retried. */
    @Transactional
    public void requeue(Long payoutId, String why) {
        Payout p = payouts.lockById(payoutId).orElseThrow();
        if (p.getStatus() == PayoutStatus.PROCESSING) {
            Instant now = Instant.now(clock);
            if (p.getAttempts() >= props.payouts().maxAttempts()) {
                fail(p, "Provider never received the transfer after " + p.getAttempts() + " attempts", now);
            } else {
                p.scheduleRetry(now, why, now);
                recorder.updatePayoutStatus(p.getId(), TransactionStatus.RETRYING);
            }
        }
    }
}
