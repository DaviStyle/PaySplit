package com.paysplit.allocation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SplitRunRepository extends JpaRepository<SplitRun, Long> {

    boolean existsByUserIdAndCycleKey(Long userId, String cycleKey);

    Optional<SplitRun> findByUserIdAndCycleKey(Long userId, String cycleKey);

    Optional<SplitRun> findByIdAndUserId(Long id, Long userId);

    Page<SplitRun> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Optional<SplitRun> findFirstByUserIdOrderByCreatedAtDesc(Long userId);
}
