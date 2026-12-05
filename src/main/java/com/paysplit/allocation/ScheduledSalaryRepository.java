package com.paysplit.allocation;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface ScheduledSalaryRepository
        extends JpaRepository<ScheduledSalary, Long> {

    List<ScheduledSalary> findByStatusAndExecutionTimeLessThanEqual(
            String status,
            LocalDateTime executionTime);

    List<ScheduledSalary> findByStatus(String status);
}