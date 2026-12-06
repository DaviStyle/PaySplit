package com.paysplit.beneficiary;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class BeneficiaryDtos {

    private BeneficiaryDtos() {
    }

    public record CreateBeneficiaryRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull BeneficiaryCategory category,
            @NotBlank @Size(max = 100) String bankName,
            @NotBlank @Pattern(regexp = "^\\d{3,6}$", message = "Bank code must be 3-6 digits") String bankCode,
            @NotBlank @Pattern(regexp = "^\\d{10}$", message = "Account number must be exactly 10 digits (NUBAN)") String accountNumber) {}

    public record UpdateBeneficiaryRequest(@Size(min = 1, max = 100) String name, BeneficiaryCategory category) {}

    public record BeneficiaryView(Long id, String name, BeneficiaryCategory category, String bankName, String bankCode,
                                  String maskedAccountNumber, String accountName, String currency, Long splitRuleId,
                                  Instant createdAt) {}
}
