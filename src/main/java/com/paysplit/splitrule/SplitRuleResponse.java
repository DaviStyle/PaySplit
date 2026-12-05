package com.paysplit.splitrule;

import java.time.LocalDateTime;

public record SplitRuleResponse(
        Long id,
        String name,
        SplitRuleType type,
        Long amount,
        Long walletId,
        Long beneficiaryId,
        boolean active,
        LocalDateTime createdAt) {
    public static SplitRuleResponse from(SplitRule splitRule) {
        return new SplitRuleResponse(
                splitRule.getId(),
                splitRule.getName(),
                splitRule.getType(),
                splitRule.getAmount(),
                splitRule.getWalletId(),
                splitRule.getBeneficiaryId(),
                splitRule.isActive(),
                splitRule.getCreatedAt());
    }
}