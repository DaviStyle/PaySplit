package com.paysplit.wallet;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * A purpose-based savings pot inside PaySplit. It has no balance column on purpose:
 * its balance is the sum of its ledger lines.
 */
@Entity
@Table(name = "wallets")
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false)
    private String name;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WalletCategory category;
    @Column(nullable = false, length = 3)
    private String currency;
    private Long targetAmount;
    @Column(nullable = false)
    private boolean active = true;
    @Column(nullable = false)
    private Instant createdAt;
    @Column(nullable = false)
    private Instant updatedAt;

    protected Wallet() {
    }

    public Wallet(Long userId, String name, WalletCategory category, String currency, Long targetAmount, Instant now) {
        this.userId = userId;
        this.name = name;
        this.category = category;
        this.currency = currency;
        this.targetAmount = targetAmount;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void update(String name, WalletCategory category, Long targetAmount, boolean clearTarget, Instant now) {
        if (name != null) this.name = name;
        if (category != null) this.category = category;
        if (clearTarget) this.targetAmount = null;
        else if (targetAmount != null) this.targetAmount = targetAmount;
        this.updatedAt = now;
    }

    public void deactivate(Instant now) {
        this.active = false;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getName() { return name; }
    public WalletCategory getCategory() { return category; }
    public String getCurrency() { return currency; }
    public Long getTargetAmount() { return targetAmount; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
}
