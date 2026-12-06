package com.paysplit.transaction;

import java.time.Instant;

public record TransactionView(Long id, TransactionType type, Direction direction, long amount, String currency,
                              TransactionStatus status, String reference, String description, String counterparty,
                              Long walletId, Long beneficiaryId, Long payoutId, Long splitRunId,
                              Instant createdAt, Instant updatedAt) {

    public static TransactionView from(Transaction t) {
        return new TransactionView(t.getId(), t.getType(), t.getDirection(), t.getAmount(), t.getCurrency(),
                t.getStatus(), t.getReference(), t.getDescription(), t.getCounterparty(), t.getWalletId(),
                t.getBeneficiaryId(), t.getPayoutId(), t.getSplitRunId(), t.getCreatedAt(), t.getUpdatedAt());
    }
}
