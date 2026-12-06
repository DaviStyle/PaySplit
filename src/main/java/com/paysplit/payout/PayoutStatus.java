package com.paysplit.payout;

/**
 * PENDING    created with the split, money held in PAYOUTS_IN_TRANSIT, not yet sent
 * PROCESSING sent to the provider (or being sent); waiting for the provider's final answer
 * RETRYING   a transient error (timeout/5xx); will be resent with the SAME reference
 * SUCCESS    provider confirmed; money left PaySplit
 * FAILED     provider definitively refused; held money released back to the salary account
 * REVERSED   provider reversed a previously successful transfer; money returned to the salary account
 */
public enum PayoutStatus {
    PENDING, PROCESSING, RETRYING, SUCCESS, FAILED, REVERSED;

    public boolean isTerminal() {
        return this == FAILED || this == REVERSED;
    }
}
