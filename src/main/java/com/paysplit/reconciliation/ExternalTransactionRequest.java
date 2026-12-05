package com.paysplit.reconciliation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ExternalTransactionRequest(

        @NotBlank(message = "Transaction reference is required") String reference,

        @NotNull(message = "Transaction amount is required") @Positive(message = "Transaction amount must be positive") Long amount,

        @NotBlank(message = "Currency is required") String currency

) {
}
