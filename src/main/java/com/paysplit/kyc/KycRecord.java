package com.paysplit.kyc;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * A user's verification state. The raw NIN/BVN is never stored: only a keyed hash (to detect reuse
 * across accounts) and the last 4 digits (for display).
 */
@Entity
@Table(name = "kyc_records")
public class KycRecord {

    public static final int MAX_ATTEMPTS = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private Long userId;
    @Column(nullable = false)
    private String country;
    @Enumerated(EnumType.STRING)
    private IdType idType;
    private String idHash;
    private String idLast4;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private KycStatus status;
    private String provider;
    private String providerReference;
    private Instant identityVerifiedAt;
    private Instant livenessVerifiedAt;
    private Instant approvedAt;
    private String failureReason;
    @Column(nullable = false)
    private int attempts;
    @Column(nullable = false)
    private Instant createdAt;
    @Column(nullable = false)
    private Instant updatedAt;
    @Version
    private long version;

    protected KycRecord() {
    }

    public KycRecord(Long userId, String country, Instant now) {
        this.userId = userId;
        this.country = country;
        this.status = KycStatus.NOT_STARTED;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void identityVerified(IdType idType, String idHash, String idLast4, String provider, String providerRef, Instant now) {
        this.idType = idType;
        this.idHash = idHash;
        this.idLast4 = idLast4;
        this.provider = provider;
        this.providerReference = providerRef;
        this.identityVerifiedAt = now;
        this.status = KycStatus.IN_PROGRESS;
        this.failureReason = null;
        this.updatedAt = now;
    }

    public void livenessPassed(String providerRef, Instant now) {
        this.livenessVerifiedAt = now;
        this.approvedAt = now;
        this.providerReference = providerRef;
        this.status = KycStatus.APPROVED;
        this.failureReason = null;
        this.updatedAt = now;
    }

    public void actionRequired(String reason, Instant now) {
        this.status = KycStatus.ACTION_REQUIRED;
        this.failureReason = reason;
        this.updatedAt = now;
    }

    public void reject(String reason, Instant now) {
        this.status = KycStatus.REJECTED;
        this.failureReason = reason;
        this.updatedAt = now;
    }

    public void changeCountry(String country, Instant now) {
        this.country = country;
        this.updatedAt = now;
    }

    public void countAttempt() { attempts++; }

    public boolean isApproved() { return status == KycStatus.APPROVED; }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getCountry() { return country; }
    public IdType getIdType() { return idType; }
    public String getIdHash() { return idHash; }
    public String getIdLast4() { return idLast4; }
    public KycStatus getStatus() { return status; }
    public String getProviderReference() { return providerReference; }
    public String getProvider() { return provider; }
    public Instant getIdentityVerifiedAt() { return identityVerifiedAt; }
    public Instant getLivenessVerifiedAt() { return livenessVerifiedAt; }
    public Instant getApprovedAt() { return approvedAt; }
    public String getFailureReason() { return failureReason; }
    public int getAttempts() { return attempts; }
}
