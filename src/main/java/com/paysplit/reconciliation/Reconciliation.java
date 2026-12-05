package com.paysplit.reconciliation;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "reconciliations")
public class Reconciliation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String externalReference;

    private String internalReference;

    @Column(nullable = false)
    private Long externalAmount;

    private Long internalAmount;

    @Column(nullable = false)
    private String externalCurrency;

    private String internalCurrency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReconciliationStatus status;

    @Column(nullable = false)
    private LocalDateTime reconciledAt;

    protected Reconciliation() {
    }

    public Reconciliation(
            String externalReference,
            String internalReference,
            Long externalAmount,
            Long internalAmount,
            String externalCurrency,
            String internalCurrency,
            ReconciliationStatus status) {

        this.externalReference = externalReference;
        this.internalReference = internalReference;
        this.externalAmount = externalAmount;
        this.internalAmount = internalAmount;
        this.externalCurrency = externalCurrency;
        this.internalCurrency = internalCurrency;
        this.status = status;
        this.reconciledAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getExternalReference() {
        return externalReference;
    }

    public String getInternalReference() {
        return internalReference;
    }

    public Long getExternalAmount() {
        return externalAmount;
    }

    public Long getInternalAmount() {
        return internalAmount;
    }

    public String getExternalCurrency() {
        return externalCurrency;
    }

    public String getInternalCurrency() {
        return internalCurrency;
    }

    public ReconciliationStatus getStatus() {
        return status;
    }

    public LocalDateTime getReconciledAt() {
        return reconciledAt;
    }
}