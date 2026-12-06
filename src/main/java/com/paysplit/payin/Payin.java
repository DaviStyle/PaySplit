package com.paysplit.payin;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.time.Instant;

/**
 * A confirmed incoming salary payment. (provider, providerReference) is unique, so the same provider
 * notification can never be credited twice, however many times it is delivered.
 */
@Entity
@Immutable
@Table(name = "payins")
public class Payin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false)
    private String provider;
    @Column(nullable = false)
    private String providerReference;
    @Column(nullable = false)
    private long amount;
    @Column(nullable = false, length = 3)
    private String currency;
    @Column(nullable = false, length = 7)
    private String cycleKey;
    /** WEBHOOK (real provider notification) or ADMIN_TEST (admin-initiated sandbox pay-in). */
    @Column(nullable = false)
    private String source;
    @Column(nullable = false)
    private Instant receivedAt;
    @Column(nullable = false)
    private Instant createdAt;

    protected Payin() {
    }

    public Payin(Long userId, String provider, String providerReference, long amount, String currency, String cycleKey,
                 String source, Instant receivedAt, Instant createdAt) {
        this.userId = userId;
        this.provider = provider;
        this.providerReference = providerReference;
        this.amount = amount;
        this.currency = currency;
        this.cycleKey = cycleKey;
        this.source = source;
        this.receivedAt = receivedAt;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getProvider() { return provider; }
    public String getProviderReference() { return providerReference; }
    public long getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getCycleKey() { return cycleKey; }
    public String getSource() { return source; }
    public Instant getReceivedAt() { return receivedAt; }
}
