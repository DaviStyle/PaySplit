package com.paysplit.allocation;

/** What started a split: salary arrival, the pay-cycle scheduler (catch-up), or the user's Run Now. */
public enum SplitTrigger { PAYIN, SCHEDULED, MANUAL }
