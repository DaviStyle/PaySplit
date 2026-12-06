package com.paysplit.reconciliation;

import com.paysplit.ledger.JournalLineRepository;
import com.paysplit.payin.Payin;
import com.paysplit.payin.PayinRepository;
import com.paysplit.payment.PaymentProvider;
import com.paysplit.payment.PaymentProvider.TransferState;
import com.paysplit.payout.Payout;
import com.paysplit.payout.PayoutRepository;
import com.paysplit.payout.PayoutService;
import com.paysplit.payout.PayoutStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Reconciles our records against the provider, which is the record of truth for money that left or arrived.
 * <ul>
 *   <li>{@link #sweepPayouts()} (every 30 min): asks the provider for every payout stuck in flight and applies the
 *       authoritative state; mismatches are recorded.</li>
 *   <li>{@link #checkLedger()}: total debits must equal total credits per currency.</li>
 *   <li>{@link #reconcileStatement}: compares an uploaded provider statement with our pay-ins and payouts.</li>
 * </ul>
 */
@Service
public class ReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationService.class);
    private static final Duration STALE_AFTER = Duration.ofMinutes(10);

    private final PayoutRepository payouts;
    private final PayinRepository payins;
    private final PayoutService payoutService;
    private final PaymentProvider provider;
    private final JournalLineRepository lines;
    private final ReconciliationRepository repository;
    private final Clock clock;

    public ReconciliationService(PayoutRepository payouts, PayinRepository payins, PayoutService payoutService,
                                 PaymentProvider provider, JournalLineRepository lines,
                                 ReconciliationRepository repository, Clock clock) {
        this.payouts = payouts;
        this.payins = payins;
        this.payoutService = payoutService;
        this.provider = provider;
        this.lines = lines;
        this.repository = repository;
        this.clock = clock;
    }

    @Scheduled(cron = "${paysplit.scheduler.reconciliation-cron}")
    public void scheduled() {
        ReconciliationResult r = sweepPayouts();
        checkLedger();
        if (r.mismatched() + r.autoResolved() > 0) {
            log.warn("Reconciliation: {} checked, {} auto-resolved, {} mismatched", r.checked(), r.autoResolved(), r.mismatched());
        }
    }

    public ReconciliationResult sweepPayouts() {
        Instant now = Instant.now(clock);
        List<Payout> stale = payouts.findStale(EnumSet.of(PayoutStatus.PROCESSING), now.minus(STALE_AFTER), PageRequest.of(0, 100));
        List<Reconciliation> findings = new ArrayList<>();
        int matched = 0, resolved = 0, mismatched = 0;
        for (Payout p : stale) {
            var truth = provider.fetchTransfer(p.getReference());
            if (truth.retryable() && truth.state() == TransferState.PENDING) {
                continue; // provider unreachable right now; next sweep
            }
            switch (truth.state()) {
                case SUCCESS, FAILED, REVERSED -> {
                    payoutService.applyProviderState(p.getReference(), truth.state(), truth.message());
                    findings.add(save("PAYOUT_SWEEP", p, truth.state().name(), ReconciliationStatus.AUTO_RESOLVED,
                            "Applied provider state to stuck payout"));
                    resolved++;
                }
                case NOT_FOUND -> {
                    // The provider never received it: re-sending with the same reference is safe.
                    payoutService.requeue(p.getId(), "Provider has no record; re-queued");
                    findings.add(save("PAYOUT_SWEEP", p, "NOT_FOUND", ReconciliationStatus.MISSING_AT_PROVIDER,
                            "Re-queued with the same reference"));
                    mismatched++;
                }
                case PENDING -> matched++;
            }
        }
        // Also verify terminal payouts updated in the last day still agree with the provider.
        for (Payout p : payouts.findStale(EnumSet.of(PayoutStatus.SUCCESS, PayoutStatus.FAILED), now, PageRequest.of(0, 50))) {
            if (p.getUpdatedAt().isBefore(now.minus(Duration.ofDays(1)))) continue;
            var truth = provider.fetchTransfer(p.getReference());
            if (truth.retryable()) continue;
            boolean agree = (p.getStatus() == PayoutStatus.SUCCESS && truth.state() == TransferState.SUCCESS)
                    || (p.getStatus() == PayoutStatus.FAILED && (truth.state() == TransferState.FAILED || truth.state() == TransferState.NOT_FOUND));
            if (agree) {
                matched++;
            } else if (p.getStatus() == PayoutStatus.SUCCESS && truth.state() == TransferState.REVERSED) {
                payoutService.applyProviderState(p.getReference(), TransferState.REVERSED, "Reversed by provider");
                findings.add(save("PAYOUT_SWEEP", p, "REVERSED", ReconciliationStatus.AUTO_RESOLVED, "Reversal applied"));
                resolved++;
            } else {
                findings.add(save("PAYOUT_SWEEP", p, truth.state().name(), ReconciliationStatus.STATUS_MISMATCH,
                        "Needs manual review: we have " + p.getStatus() + ", provider has " + truth.state()));
                mismatched++;
            }
        }
        return new ReconciliationResult(stale.size(), matched, mismatched, resolved, findings);
    }

    /** Double-entry invariant: for each currency, total debits == total credits. */
    @Transactional
    public List<Reconciliation> checkLedger() {
        List<Reconciliation> out = new ArrayList<>();
        for (Object[] row : lines.trialBalance()) {
            long debits = ((Number) row[1]).longValue();
            long credits = ((Number) row[2]).longValue();
            if (debits != credits) {
                out.add(repository.save(new Reconciliation("LEDGER", "TRIAL_BALANCE:" + row[0], null, debits, credits,
                        (String) row[0], (String) row[0], null, null, ReconciliationStatus.LEDGER_IMBALANCE,
                        "Debits " + debits + " != credits " + credits, Instant.now(clock))));
            }
        }
        return out;
    }

    /** Compare a provider statement (admin upload) with our pay-ins and payouts by reference. */
    @Transactional
    public ReconciliationResult reconcileStatement(List<ExternalTransactionRequest> lines) {
        Set<String> seen = new HashSet<>();
        List<Reconciliation> findings = new ArrayList<>();
        int matched = 0, mismatched = 0;
        Instant now = Instant.now(clock);
        for (ExternalTransactionRequest ext : lines) {
            String ref = ext.reference().trim();
            ReconciliationStatus status;
            String internalRef = null, internalCurrency = null, internalStatus = null;
            Long internalAmount = null;
            if (!seen.add(ref)) {
                status = ReconciliationStatus.DUPLICATE_EXTERNAL;
            } else {
                Optional<Payout> payout = payouts.findByReference(ref);
                Optional<Payin> payin = payout.isPresent() ? Optional.empty() : payins.findByProviderReference(ref);
                if (payout.isEmpty() && payin.isEmpty()) {
                    status = ReconciliationStatus.MISSING_INTERNAL;
                } else {
                    internalRef = ref;
                    internalAmount = payout.map(Payout::getAmount).orElseGet(() -> payin.get().getAmount());
                    internalCurrency = payout.map(Payout::getCurrency).orElseGet(() -> payin.get().getCurrency());
                    internalStatus = payout.map(p -> p.getStatus().name()).orElse("SUCCESS");
                    if (!internalCurrency.equals(ext.currency())) status = ReconciliationStatus.CURRENCY_MISMATCH;
                    else if (internalAmount.longValue() != ext.amount()) status = ReconciliationStatus.AMOUNT_MISMATCH;
                    else if (!internalStatus.equalsIgnoreCase(ext.status())) status = ReconciliationStatus.STATUS_MISMATCH;
                    else status = ReconciliationStatus.MATCHED;
                }
            }
            if (status == ReconciliationStatus.MATCHED) matched++;
            else mismatched++;
            findings.add(repository.save(new Reconciliation("STATEMENT", ref, internalRef, ext.amount(), internalAmount,
                    ext.currency(), internalCurrency, ext.status().toUpperCase(Locale.ROOT), internalStatus, status, null, now)));
        }
        return new ReconciliationResult(lines.size(), matched, mismatched, 0, findings);
    }

    private Reconciliation save(String source, Payout p, String externalStatus, ReconciliationStatus status, String note) {
        return repository.save(new Reconciliation(source, p.getReference(), p.getReference(), null, p.getAmount(), null,
                p.getCurrency(), externalStatus, p.getStatus().name(), status, note, Instant.now(clock)));
    }
}
