package com.paysplit.allocation;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "scheduled_salaries")
public class ScheduledSalary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long salaryAmount;

    @Column(nullable = false)
    private LocalDateTime executionTime;

    @Column(nullable = false)
    private String status = "SCHEDULED";

    @Column(nullable = false, unique = true)
    private String idempotencyKey;

    private LocalDateTime executedAt;

    protected ScheduledSalary() {
    }

    public ScheduledSalary(
            Long salaryAmount,
            LocalDateTime executionTime,
            String idempotencyKey) {
        this.salaryAmount = salaryAmount;
        this.executionTime = executionTime;
        this.idempotencyKey = idempotencyKey;
    }

    public Long getId() {
        return id;
    }

    public Long getSalaryAmount() {
        return salaryAmount;
    }

    public LocalDateTime getExecutionTime() {
        return executionTime;
    }

    public String getStatus() {
        return status;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public LocalDateTime getExecutedAt() {
        return executedAt;
    }

    public void markCompleted() {
        this.status = "COMPLETED";
        this.executedAt = LocalDateTime.now();
    }

    public void markFailed() {
        this.status = "FAILED";
    }
}
