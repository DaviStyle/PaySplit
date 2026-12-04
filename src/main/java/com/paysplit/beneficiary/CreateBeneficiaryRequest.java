package com.paysplit.beneficiary;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateBeneficiaryRequest(

        @NotBlank(message = "Beneficiary name is required") @Size(max = 100, message = "Name cannot exceed 100 characters") String name,

        @NotBlank(message = "Bank name is required") String bankName,

        @NotBlank(message = "Bank code is required") String bankCode,

        @NotBlank(message = "Account number is required") @Pattern(regexp = "^\\d{10}$", message = "Account number must contain exactly 10 digits") String accountNumber,

        @NotBlank(message = "Currency is required") @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be a 3-letter uppercase code") String currency

) {
}
