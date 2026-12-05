package com.paysplit.reconciliation;

import java.util.List;

public record ReconciliationResult(

        int totalExternalTransactions,

        int matched,

        int amountMismatches,

        int currencyMismatches,

        int missingInternalTransactions,

        int duplicateExternalTransactions,

        List<Reconciliation> records

) {
}