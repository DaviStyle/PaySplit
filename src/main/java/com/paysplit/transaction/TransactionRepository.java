package com.paysplit.transaction;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    Optional<Transaction> findByReference(String reference);

    Optional<Transaction> findByIdAndUserId(Long id, Long userId);

    Optional<Transaction> findByPayoutId(Long payoutId);

    List<Transaction> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    List<Transaction> findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(Long userId, Instant from, Instant to);

    List<Transaction> findByUserIdOrderByCreatedAtAsc(Long userId);
}
