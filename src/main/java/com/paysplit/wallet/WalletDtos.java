package com.paysplit.wallet;

import jakarta.validation.constraints.*;

import java.time.Instant;

public final class WalletDtos {

    private WalletDtos() {
    }

    public record CreateWalletRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull WalletCategory category,
            @Positive @Max(100_000_000_000L) Long targetAmount) {}

    public record UpdateWalletRequest(
            @Size(min = 1, max = 100) String name,
            WalletCategory category,
            @Positive @Max(100_000_000_000L) Long targetAmount,
            Boolean clearTarget) {}

    public record WithdrawRequest(@NotNull @Positive @Max(100_000_000_000L) Long amount) {}

    /** {@code progressBasisPoints}: balance / target, capped at 10000 (100%). Null when no target. */
    public record WalletView(Long id, String name, WalletCategory category, String currency, long balance,
                             Long targetAmount, Integer progressBasisPoints, Long splitRuleId, Instant createdAt) {}
}
