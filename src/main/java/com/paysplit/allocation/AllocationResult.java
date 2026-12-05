package com.paysplit.allocation;

import java.util.List;

public record AllocationResult(
        Long salaryAmount,
        Long totalAllocated,
        Long remainingAmount,
        List<AllocationItem> allocations) {
}