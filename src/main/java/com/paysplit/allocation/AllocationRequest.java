package com.paysplit.allocation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AllocationRequest(

        @NotNull(message = "Salary amount is required") @Positive(message = "Salary amount must be greater than zero") Long salaryAmount

) {
}
