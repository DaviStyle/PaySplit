package com.paysplit.auth;

import jakarta.persistence.*;

import java.time.Instant;

/** Long-lived opaque token used to get new access tokens. Stored hashed, rotated on every use. */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false, unique = true)
    private String tokenHash;
    @Column(nullable = false)
    private Instant expiresAt;
    private Instant revokedAt;
    @Column(nullable = false)
    private Instant createdAt;

    protected RefreshToken() {
    }

    public RefreshToken(Long userId, String tokenHash, Instant expiresAt, Instant now) {
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
        this.createdAt = now;
    }

    public boolean isActive(Instant now) { return revokedAt == null && now.isBefore(expiresAt); }

    public void revoke(Instant now) { if (revokedAt == null) revokedAt = now; }

    public Long getUserId() { return userId; }
}
