package com.paysplit.splitrule;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Max;

public record CreateSplitRuleRequest(

        @NotBlank(message = "Rule name is required") @Size(max = 100, message = "Rule name cannot exceed 100 characters") String name,

        @NotNull(message = "Rule type is required") SplitRuleType type,

        @NotNull(message = "Amount is required") @Positive(message = "Amount must be greater than zero") @Max(value = 100000000000L, message = "Amount is too large") Long amount,

        @Positive(message = "Wallet ID must be positive") Long walletId,

        @Positive(message = "Beneficiary ID must be positive") Long beneficiaryId

) {
}