package com.paysplit.allocation;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "salary_processing_records", uniqueConstraints = @UniqueConstraint(columnNames = "idempotency_key"))
public class SalaryProcessingRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    @Column(nullable = false)
    private Long salaryAmount;

    @Column(nullable = false)
    private String status = "PROCESSING";

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected SalaryProcessingRecord() {
    }

    public SalaryProcessingRecord(String idempotencyKey, Long salaryAmount) {
        this.idempotencyKey = idempotencyKey;
        this.salaryAmount = salaryAmount;
    }

    public Long getId() {
        return id;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Long getSalaryAmount() {
        return salaryAmount;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void markCompleted() {
        this.status = "COMPLETED";
    }
}
