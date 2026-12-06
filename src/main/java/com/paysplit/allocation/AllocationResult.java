package com.paysplit.allocation;

import java.util.List;

/** Invariant: totalAllocated + remainingAmount == availableAmount. Nothing is created or lost. */
public record AllocationResult(
        long salaryAmount,
        long availableAmount,
        long totalAllocated,
        long remainingAmount,
        boolean partial,
        List<AllocationItem> allocations) {
}
