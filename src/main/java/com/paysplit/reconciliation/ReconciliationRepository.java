package com.paysplit.reconciliation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReconciliationRepository
        extends JpaRepository<Reconciliation, Long> {

    List<Reconciliation> findByStatus(ReconciliationStatus status);
}