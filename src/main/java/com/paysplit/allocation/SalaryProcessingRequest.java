package com.paysplit.allocation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SalaryProcessingRequest(
        @NotNull @Positive Long salaryAmount,
        @NotNull String idempotencyKey) {
}
