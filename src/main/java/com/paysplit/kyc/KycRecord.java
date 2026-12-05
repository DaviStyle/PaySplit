package com.paysplit.kyc;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "kyc_records")
public class KycRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long userId;

    @Column(nullable = false)
    private String nin;

    @Column(nullable = false)
    private String bvn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private KycStatus status = KycStatus.UNVERIFIED;

    private LocalDateTime submittedAt;
    private LocalDateTime verifiedAt;

    protected KycRecord() {
    }

    public KycRecord(Long userId, String nin, String bvn) {
        this.userId = userId;
        this.nin = nin;
        this.bvn = bvn;
        this.status = KycStatus.PENDING;
        this.submittedAt = LocalDateTime.now();
    }

    public void markVerified() {
        this.status = KycStatus.VERIFIED;
        this.verifiedAt = LocalDateTime.now();
    }

    public void markRejected() {
        this.status = KycStatus.REJECTED;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public KycStatus getStatus() {
        return status;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public LocalDateTime getVerifiedAt() {
        return verifiedAt;
    }
}
