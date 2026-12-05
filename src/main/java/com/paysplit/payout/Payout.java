package com.paysplit.payout;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "payouts")
public class Payout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String reference;

    @Column(nullable = false)
    private Long beneficiaryId;

    @Column(nullable = false)
    private Long amount;

    @Column(nullable = false)
    private String currency = "NGN";

    @Column(nullable = false)
    private String status = "PENDING";

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Payout() {
    }

    public Payout(String reference, Long beneficiaryId, Long amount) {
        this.reference = reference;
        this.beneficiaryId = beneficiaryId;
        this.amount = amount;
    }

    public Long getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public Long getBeneficiaryId() {
        return beneficiaryId;
    }

    public Long getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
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