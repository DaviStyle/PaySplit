package com.paysplit.allocation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDateTime;

public record ScheduledSalaryRequest(

        @NotNull @Positive Long salaryAmount,

        @NotNull LocalDateTime executionTime

) {
}