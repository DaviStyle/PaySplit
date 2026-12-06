package com.paysplit.payout;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PayoutRepository extends JpaRepository<Payout, Long> {

    Optional<Payout> findByReference(String reference);

    List<Payout> findBySplitRunId(Long splitRunId);

    List<Payout> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Optional<Payout> findByIdAndUserId(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payout p where p.id = :id")
    Optional<Payout> lockById(Long id);

    @Query("select p.id from Payout p where p.status in ('PENDING', 'RETRYING') and (p.nextAttemptAt is null or p.nextAttemptAt <= :now) order by p.createdAt")
    List<Long> findDueIds(Instant now, Pageable pageable);

    @Query("select p from Payout p where p.status in :statuses and p.updatedAt < :before order by p.updatedAt")
    List<Payout> findStale(Collection<PayoutStatus> statuses, Instant before, Pageable pageable);

    /**
     * Atomically claims a payout for sending. Only one caller can move it out of PENDING/RETRYING, so two
     * scheduler threads or instances can never send the same payout concurrently.
     */
    @Modifying(clearAutomatically = true)
    @Query("update Payout p set p.status = 'PROCESSING', p.attempts = p.attempts + 1, p.updatedAt = :now, p.version = p.version + 1 "
            + "where p.id = :id and p.status in ('PENDING', 'RETRYING') and (p.nextAttemptAt is null or p.nextAttemptAt <= :now)")
    int claim(Long id, Instant now);

    @Query("select coalesce(sum(p.amount), 0) from Payout p where p.userId = :userId and p.createdAt >= :since and p.status <> 'FAILED'")
    long outflowSince(Long userId, Instant since);
}
