package com.paysplit.reconciliation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationRepository extends JpaRepository<Reconciliation, Long> {

    Page<Reconciliation> findAllByOrderByReconciledAtDesc(Pageable pageable);

    Page<Reconciliation> findByStatusOrderByReconciledAtDesc(ReconciliationStatus status, Pageable pageable);
}
