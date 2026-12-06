package com.paysplit.splitrule;

import jakarta.validation.constraints.*;

import java.time.Instant;

public final class SplitRuleDtos {

    private SplitRuleDtos() {
    }

    public record CreateSplitRuleRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull SplitRuleType type,
            @NotNull @Positive @Max(value = 100_000_000_000L, message = "Amount is too large") Long amount,
            @Positive Long walletId,
            @Positive Long beneficiaryId,
            @NotNull @Min(1) @Max(1000) Integer priority,
            Boolean activate) {

        @com.fasterxml.jackson.annotation.JsonIgnore // validation helper, not a JSON field
        @AssertTrue(message = "A split rule must target exactly one wallet or beneficiary")
        public boolean isSingleDestination() {
            return (walletId == null) != (beneficiaryId == null);
        }

        @com.fasterxml.jackson.annotation.JsonIgnore // validation helper, not a JSON field
        @AssertTrue(message = "Percentage is in basis points and cannot exceed 10000 (100%)")
        public boolean isPercentageInRange() {
            return type != SplitRuleType.PERCENTAGE || amount == null || amount <= 10_000;
        }
    }

    public record UpdateSplitRuleRequest(
            @Size(min = 1, max = 100) String name,
            SplitRuleType type,
            @Positive @Max(100_000_000_000L) Long amount,
            @Min(1) @Max(1000) Integer priority) {}

    public record SplitRuleView(Long id, String name, SplitRuleType type, long amount, String destinationType,
                                Long destinationId, String destinationName, int priority, SplitRuleStatus status,
                                Instant createdAt, Instant updatedAt) {}
}
