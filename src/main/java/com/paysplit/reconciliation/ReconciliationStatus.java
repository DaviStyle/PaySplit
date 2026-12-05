package com.paysplit.reconciliation;

public enum ReconciliationStatus {
    MATCHED,
    AMOUNT_MISMATCH,
    CURRENCY_MISMATCH,
    MISSING_INTERNAL,
    DUPLICATE_EXTERNAL
}