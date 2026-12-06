package com.paysplit.auth;

import jakarta.persistence.*;

import java.time.Instant;

/** A 6-digit code sent by email. Only its keyed hash is stored. */
@Entity
@Table(name = "one_time_codes")
public class OneTimeCode {

    public static final int MAX_ATTEMPTS = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CodePurpose purpose;
    @Column(nullable = false)
    private String codeHash;
    @Column(nullable = false)
    private Instant expiresAt;
    private Instant usedAt;
    @Column(nullable = false)
    private int attempts;
    @Column(nullable = false)
    private Instant createdAt;

    protected OneTimeCode() {
    }

    public OneTimeCode(Long userId, CodePurpose purpose, String codeHash, Instant expiresAt, Instant now) {
        this.userId = userId;
        this.purpose = purpose;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.createdAt = now;
    }

    public boolean isUsable(Instant now) {
        return usedAt == null && now.isBefore(expiresAt) && attempts < MAX_ATTEMPTS;
    }

    public void recordAttempt() { attempts++; }

    public void markUsed(Instant now) { usedAt = now; }

    public void invalidate(Instant now) { if (usedAt == null) usedAt = now; }

    public Long getUserId() { return userId; }
    public String getCodeHash() { return codeHash; }
    public Instant getCreatedAt() { return createdAt; }
}
