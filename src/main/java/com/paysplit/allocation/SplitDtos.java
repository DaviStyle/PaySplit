package com.paysplit.allocation;

import java.time.Instant;
import java.util.List;

public final class SplitDtos {

    private SplitDtos() {
    }

    public record SplitRunItemView(Long ruleId, String ruleName, String destinationType, Long destinationId,
                                   int priority, long requestedAmount, long allocatedAmount, AllocationOutcome outcome,
                                   Long payoutId) {}

    public record SplitRunView(Long id, String cycleKey, SplitTrigger trigger, SplitRunStatus status, String currency,
                               long incomeAmount, long availableAmount, long allocatedAmount, long remainderAmount,
                               Instant createdAt, Instant completedAt, List<SplitRunItemView> items) {

        public static SplitRunView from(SplitRun r) {
            return new SplitRunView(r.getId(), r.getCycleKey(), r.getTrigger(), r.getStatus(), r.getCurrency(),
                    r.getIncomeAmount(), r.getAvailableAmount(), r.getAllocatedAmount(), r.getRemainderAmount(),
                    r.getCreatedAt(), r.getCompletedAt(), r.getItems().stream().map(i -> new SplitRunItemView(
                            i.getRuleId(), i.getRuleName(), i.getDestinationType(), i.getDestinationId(),
                            i.getPriority(), i.getRequestedAmount(), i.getAllocatedAmount(), i.getOutcome(),
                            i.getPayoutId())).toList());
        }
    }
}
