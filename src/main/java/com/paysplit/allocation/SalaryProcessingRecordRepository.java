package com.paysplit.allocation;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SalaryProcessingRecordRepository
        extends JpaRepository<SalaryProcessingRecord, Long> {

    Optional<SalaryProcessingRecord> findByIdempotencyKey(String idempotencyKey);
}
