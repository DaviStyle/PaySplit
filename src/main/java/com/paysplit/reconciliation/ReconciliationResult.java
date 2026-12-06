package com.paysplit.reconciliation;

import java.util.List;

public record ReconciliationResult(int checked, int matched, int mismatched, int autoResolved,
                                   List<Reconciliation> findings) {
}
