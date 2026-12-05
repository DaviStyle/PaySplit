package com.paysplit.allocation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SalaryWebhookRequest(
        @NotBlank String eventId,
        @NotBlank String accountReference,
        @NotNull @Positive Long amount) {
}
