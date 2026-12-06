package com.paysplit.reconciliation;

public enum ReconciliationStatus {
    MATCHED,
    AMOUNT_MISMATCH,
    CURRENCY_MISMATCH,
    STATUS_MISMATCH,
    MISSING_INTERNAL,
    MISSING_AT_PROVIDER,
    DUPLICATE_EXTERNAL,
    AUTO_RESOLVED,
    LEDGER_IMBALANCE
}
