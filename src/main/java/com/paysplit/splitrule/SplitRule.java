package com.paysplit.splitrule;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "split_rules")
public class SplitRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false)
    private String name;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SplitRuleType type;
    /** Minor units for FIXED, basis points for PERCENTAGE. */
    @Column(nullable = false)
    private long amount;
    @Column(unique = true)
    private Long walletId;
    @Column(unique = true)
    private Long beneficiaryId;
    /** Lower runs first. */
    @Column(nullable = false)
    private int priority;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SplitRuleStatus status;
    @Column(nullable = false)
    private Instant createdAt;
    @Column(nullable = false)
    private Instant updatedAt;
    @Version
    private long version;

    protected SplitRule() {
    }

    public SplitRule(Long userId, String name, SplitRuleType type, long amount, Long walletId, Long beneficiaryId,
                     int priority, Instant now) {
        this.userId = userId;
        this.name = name;
        this.type = type;
        this.amount = amount;
        this.walletId = walletId;
        this.beneficiaryId = beneficiaryId;
        this.priority = priority;
        this.status = SplitRuleStatus.DRAFT;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void reconfigure(String name, SplitRuleType type, Long amount, Integer priority, Instant now) {
        if (name != null) this.name = name;
        if (type != null) this.type = type;
        if (amount != null) this.amount = amount;
        if (priority != null) this.priority = priority;
        this.updatedAt = now;
    }

    public void changeStatus(SplitRuleStatus status, Instant now) {
        this.status = status;
        this.updatedAt = now;
    }

    public String destinationType() { return walletId != null ? "WALLET" : "BENEFICIARY"; }

    public Long destinationId() { return walletId != null ? walletId : beneficiaryId; }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getName() { return name; }
    public SplitRuleType getType() { return type; }
    public long getAmount() { return amount; }
    public Long getWalletId() { return walletId; }
    public Long getBeneficiaryId() { return beneficiaryId; }
    public int getPriority() { return priority; }
    public SplitRuleStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
