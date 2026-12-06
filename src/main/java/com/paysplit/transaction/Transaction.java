package com.paysplit.transaction;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * User-facing record of one money movement (history, receipts, statements).
 * Balances never come from here; they come from the ledger.
 */
@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Direction direction;
    @Column(nullable = false)
    private long amount;
    @Column(nullable = false, length = 3)
    private String currency;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionStatus status;
    @Column(nullable = false, unique = true)
    private String reference;
    @Column(nullable = false)
    private String description;
    private String counterparty;
    private Long walletId;
    private Long beneficiaryId;
    private Long payoutId;
    private Long splitRunId;
    @Column(nullable = false)
    private Instant createdAt;
    @Column(nullable = false)
    private Instant updatedAt;

    protected Transaction() {
    }

    public Transaction(Long userId, TransactionType type, Direction direction, long amount, String currency,
                       TransactionStatus status, String reference, String description, String counterparty, Instant now) {
        this.userId = userId;
        this.type = type;
        this.direction = direction;
        this.amount = amount;
        this.currency = currency;
        this.status = status;
        this.reference = reference;
        this.description = description;
        this.counterparty = counterparty;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Transaction withLinks(Long walletId, Long beneficiaryId, Long payoutId, Long splitRunId) {
        this.walletId = walletId;
        this.beneficiaryId = beneficiaryId;
        this.payoutId = payoutId;
        this.splitRunId = splitRunId;
        return this;
    }

    public void changeStatus(TransactionStatus status, Instant now) {
        this.status = status;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public TransactionType getType() { return type; }
    public Direction getDirection() { return direction; }
    public long getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public TransactionStatus getStatus() { return status; }
    public String getReference() { return reference; }
    public String getDescription() { return description; }
    public String getCounterparty() { return counterparty; }
    public Long getWalletId() { return walletId; }
    public Long getBeneficiaryId() { return beneficiaryId; }
    public Long getPayoutId() { return payoutId; }
    public Long getSplitRunId() { return splitRunId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
