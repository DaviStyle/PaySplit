package com.paysplit.allocation;

public record AllocationItem(
        Long splitRuleId,
        String ruleName,
        String destinationType,
        Long destinationId,
        int priority,
        long requestedAmount,
        long allocatedAmount,
        AllocationOutcome outcome) {
}
