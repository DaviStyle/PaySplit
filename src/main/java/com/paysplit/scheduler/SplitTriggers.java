package com.paysplit.scheduler;

import com.paysplit.allocation.SplitExecutionService;
import com.paysplit.allocation.SplitTrigger;
import com.paysplit.common.ApiException;
import com.paysplit.payin.SalaryReceivedEvent;
import com.paysplit.payout.PayoutRepository;
import com.paysplit.payout.PayoutService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Event wiring, run after the triggering transaction commits:
 * salary confirmed -> run the split; split committed -> send its payouts immediately (the scheduler is the safety net).
 */
@Component
public class SplitTriggers {

    private static final Logger log = LoggerFactory.getLogger(SplitTriggers.class);

    private final SplitExecutionService execution;
    private final PayoutService payoutService;
    private final PayoutRepository payouts;

    public SplitTriggers(SplitExecutionService execution, PayoutService payoutService, PayoutRepository payouts) {
        this.execution = execution;
        this.payoutService = payoutService;
        this.payouts = payouts;
    }

    @Async
    @TransactionalEventListener
    public void onSalaryReceived(SalaryReceivedEvent event) {
        try {
            execution.runCurrentCycle(event.userId(), SplitTrigger.PAYIN);
        } catch (ApiException e) {
            // e.g. KYC missing, no active rules, already split: the scheduler or Run Now will handle it later.
            log.info("Automatic split skipped for user {}: {}", event.userId(), e.getCode());
        }
    }

    @Async
    @TransactionalEventListener
    public void onSplitCompleted(SplitExecutionService.SplitCompletedEvent event) {
        payouts.findBySplitRunId(event.splitRunId()).forEach(p -> payoutService.dispatch(p.getId()));
    }
}
