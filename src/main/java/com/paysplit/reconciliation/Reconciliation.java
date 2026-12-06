package com.paysplit.reconciliation;

import jakarta.persistence.*;

import java.time.Instant;

/** One reconciliation finding: our record vs the provider's (or the ledger's own invariant). */
@Entity
@Table(name = "reconciliations")
public class Reconciliation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    /** PAYOUT_SWEEP (automatic, against provider API), STATEMENT (admin upload), LEDGER (trial balance). */
    @Column(nullable = false)
    private String source;
    @Column(nullable = false)
    private String externalReference;
    private String internalReference;
    private Long externalAmount;
    private Long internalAmount;
    private String externalCurrency;
    private String internalCurrency;
    private String externalStatus;
    private String internalStatus;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReconciliationStatus status;
    private String note;
    @Column(nullable = false)
    private Instant reconciledAt;

    protected Reconciliation() {
    }

    public Reconciliation(String source, String externalReference, String internalReference, Long externalAmount,
                          Long internalAmount, String externalCurrency, String internalCurrency, String externalStatus,
                          String internalStatus, ReconciliationStatus status, String note, Instant reconciledAt) {
        this.source = source;
        this.externalReference = externalReference;
        this.internalReference = internalReference;
        this.externalAmount = externalAmount;
        this.internalAmount = internalAmount;
        this.externalCurrency = externalCurrency;
        this.internalCurrency = internalCurrency;
        this.externalStatus = externalStatus;
        this.internalStatus = internalStatus;
        this.status = status;
        this.note = note;
        this.reconciledAt = reconciledAt;
    }

    public Long getId() { return id; }
    public String getSource() { return source; }
    public String getExternalReference() { return externalReference; }
    public String getInternalReference() { return internalReference; }
    public Long getExternalAmount() { return externalAmount; }
    public Long getInternalAmount() { return internalAmount; }
    public String getExternalCurrency() { return externalCurrency; }
    public String getInternalCurrency() { return internalCurrency; }
    public String getExternalStatus() { return externalStatus; }
    public String getInternalStatus() { return internalStatus; }
    public ReconciliationStatus getStatus() { return status; }
    public String getNote() { return note; }
    public Instant getReconciledAt() { return reconciledAt; }
}
