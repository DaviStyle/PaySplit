package com.paysplit.payout;

import jakarta.persistence.*;

import java.time.Instant;

/** One transfer to a beneficiary. {@code reference} is deterministic and unique: our idempotency key with the provider. */
@Entity
@Table(name = "payouts")
public class Payout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    private Long splitRunId;
    @Column(nullable = false)
    private Long beneficiaryId;
    @Column(nullable = false)
    private long amount;
    @Column(nullable = false, length = 3)
    private String currency;
    @Column(nullable = false, unique = true)
    private String reference;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PayoutStatus status;
    private String providerTransferCode;
    @Column(nullable = false)
    private int attempts;
    private Instant nextAttemptAt;
    private String lastError;
    @Column(nullable = false)
    private Instant createdAt;
    @Column(nullable = false)
    private Instant updatedAt;
    @Version
    private long version;

    protected Payout() {
    }

    public Payout(Long userId, Long splitRunId, Long beneficiaryId, long amount, String currency, String reference, Instant now) {
        this.userId = userId;
        this.splitRunId = splitRunId;
        this.beneficiaryId = beneficiaryId;
        this.amount = amount;
        this.currency = currency;
        this.reference = reference;
        this.status = PayoutStatus.PENDING;
        this.createdAt = now;
        this.updatedAt = now;
    }

    void transition(PayoutStatus to, String error, Instant now) {
        this.status = to;
        if (error != null) this.lastError = error.length() > 250 ? error.substring(0, 250) : error;
        this.updatedAt = now;
    }

    void scheduleRetry(Instant at, String error, Instant now) {
        transition(PayoutStatus.RETRYING, error, now);
        this.nextAttemptAt = at;
    }

    void providerCode(String code) {
        if (code != null) this.providerTransferCode = code;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getSplitRunId() { return splitRunId; }
    public Long getBeneficiaryId() { return beneficiaryId; }
    public long getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getReference() { return reference; }
    public PayoutStatus getStatus() { return status; }
    public String getProviderTransferCode() { return providerTransferCode; }
    public int getAttempts() { return attempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public String getLastError() { return lastError; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
