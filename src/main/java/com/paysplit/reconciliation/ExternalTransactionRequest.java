package com.paysplit.reconciliation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/** One line of a provider statement (e.g. exported from the Paystack dashboard). Amount in kobo. */
public record ExternalTransactionRequest(
        @NotBlank String reference,
        @NotNull @Positive Long amount,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        @NotBlank String status) {
}
