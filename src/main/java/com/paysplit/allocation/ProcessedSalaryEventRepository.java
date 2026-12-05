package com.paysplit.allocation;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ProcessedSalaryEventRepository
        extends JpaRepository<ProcessedSalaryEvent, Long> {

    Optional<ProcessedSalaryEvent> findByEventId(String eventId);
}