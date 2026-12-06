package com.paysplit.transaction;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/** Writes the activity feed alongside each ledger posting (same transaction). */
@Service
public class TransactionRecorder {

    private final TransactionRepository repository;
    private final Clock clock;

    public TransactionRecorder(TransactionRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Transaction record(Long userId, TransactionType type, Direction direction, long amount, String currency,
                              TransactionStatus status, String reference, String description, String counterparty,
                              Long walletId, Long beneficiaryId, Long payoutId, Long splitRunId) {
        return repository.findByReference(reference).orElseGet(() -> repository.save(
                new Transaction(userId, type, direction, amount, currency, status, reference, description, counterparty,
                        Instant.now(clock)).withLinks(walletId, beneficiaryId, payoutId, splitRunId)));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void updatePayoutStatus(Long payoutId, TransactionStatus status) {
        repository.findByPayoutId(payoutId).ifPresent(t -> t.changeStatus(status, Instant.now(clock)));
    }
}
