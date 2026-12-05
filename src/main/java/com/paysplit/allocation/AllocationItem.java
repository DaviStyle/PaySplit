package com.paysplit.allocation;

public record AllocationItem(
        Long splitRuleId,
        String ruleName,
        String destinationType,
        Long destinationId,
        Long allocatedAmount) {
}
