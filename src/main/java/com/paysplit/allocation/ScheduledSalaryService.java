package com.paysplit.allocation;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class ScheduledSalaryService {

    private final ScheduledSalaryRepository repository;
    private final SalaryProcessingService salaryProcessingService;

    public ScheduledSalaryService(
            ScheduledSalaryRepository repository,
            SalaryProcessingService salaryProcessingService) {
        this.repository = repository;
        this.salaryProcessingService = salaryProcessingService;
    }

    public ScheduledSalary scheduleSalary(ScheduledSalaryRequest request) {

        if (request.executionTime().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "Execution time must be in the future");
        }

        ScheduledSalary scheduledSalary = new ScheduledSalary(
                request.salaryAmount(),
                request.executionTime(),
                "scheduled-" + UUID.randomUUID());

        return repository.save(scheduledSalary);
    }

    public List<ScheduledSalary> getAllScheduledSalaries() {
        return repository.findAll();
    }

    public List<ScheduledSalary> getPendingScheduledSalaries() {
        return repository.findByStatus("SCHEDULED");
    }

    @Transactional
    public void executeDueSalaries() {

        List<ScheduledSalary> dueSalaries = repository.findByStatusAndExecutionTimeLessThanEqual(
                "SCHEDULED",
                LocalDateTime.now());

        for (ScheduledSalary scheduledSalary : dueSalaries) {

            try {
                salaryProcessingService.processSalary(
                        scheduledSalary.getSalaryAmount(),
                        scheduledSalary.getIdempotencyKey(),
                        scheduledSalary.getIdempotencyKey());

                scheduledSalary.markCompleted();

            } catch (Exception exception) {

                scheduledSalary.markFailed();

            }

            repository.save(scheduledSalary);
        }
    }
}
