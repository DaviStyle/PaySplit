package com.paysplit.splitrule;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "split_rules")
public class SplitRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SplitRuleType type;

    @Column(nullable = false)
    private Long amount;

    @Column
    private Long walletId;

    @Column
    private Long beneficiaryId;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected SplitRule() {
    }

    public SplitRule(
            String name,
            SplitRuleType type,
            Long amount,
            Long walletId,
            Long beneficiaryId) {
        this.name = name;
        this.type = type;
        this.amount = amount;
        this.walletId = walletId;
        this.beneficiaryId = beneficiaryId;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public SplitRuleType getType() {
        return type;
    }

    public Long getAmount() {
        return amount;
    }

    public Long getWalletId() {
        return walletId;
    }

    public Long getBeneficiaryId() {
        return beneficiaryId;
    }

    public boolean isActive() {
        return active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}