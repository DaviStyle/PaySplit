package com.paysplit.beneficiary;

import java.time.LocalDateTime;

public record BeneficiaryResponse(
        Long id,
        String name,
        String bankName,
        String bankCode,
        String maskedAccountNumber,
        String currency,
        boolean active,
        LocalDateTime createdAt) {
    public static BeneficiaryResponse from(Beneficiary beneficiary) {
        String accountNumber = beneficiary.getAccountNumber();

        String maskedAccountNumber = "******" + accountNumber.substring(accountNumber.length() - 4);

        return new BeneficiaryResponse(
                beneficiary.getId(),
                beneficiary.getName(),
                beneficiary.getBankName(),
                beneficiary.getBankCode(),
                maskedAccountNumber,
                beneficiary.getCurrency(),
                beneficiary.isActive(),
                beneficiary.getCreatedAt());
    }
}
