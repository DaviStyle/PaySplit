package com.paysplit.wallet;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateWalletRequest(

        @NotBlank(message = "Wallet name is required") @Size(max = 100, message = "Wallet name cannot exceed 100 characters") String name,

        @NotBlank(message = "Currency is required") @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be a 3-letter uppercase code") String currency

) {
}