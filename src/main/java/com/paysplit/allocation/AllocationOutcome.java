package com.paysplit.allocation;

public enum AllocationOutcome {
    /** Paid in full. */
    ALLOCATED,
    /** Not enough left after higher-priority rules; this rule is skipped entirely for this cycle. */
    INSUFFICIENT_FUNDS,
    /** Percentage rounded down to zero (tiny salary). */
    ZERO_AMOUNT,
    /** Blocked by the user's transfer limits (set by the execution service, not the engine). */
    LIMIT_EXCEEDED
}
