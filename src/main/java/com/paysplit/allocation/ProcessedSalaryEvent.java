package com.paysplit.allocation;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "processed_salary_events", uniqueConstraints = @UniqueConstraint(columnNames = "event_id"))
public class ProcessedSalaryEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true)
    private String eventId;

    @Column(nullable = false)
    private Long amount;

    @Column(nullable = false)
    private String status = "PROCESSING";

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected ProcessedSalaryEvent() {
    }

    public ProcessedSalaryEvent(String eventId, Long amount) {
        this.eventId = eventId;
        this.amount = amount;
    }

    public Long getId() {
        return id;
    }

    public String getEventId() {
        return eventId;
    }

    public Long getAmount() {
        return amount;
    }

    public String getStatus() {
        return status;
    }

    public void markCompleted() {
        this.status = "COMPLETED";
    }
}