package com.paysplit.kyc;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class KycService {

    private final KycRepository kycRepository;

    public KycService(KycRepository kycRepository) {
        this.kycRepository = kycRepository;
    }

    @Transactional
    public KycResponse submitKyc(Long userId, KycRequest request) {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID");
        }

        KycRecord record = kycRepository.findByUserId(userId)
                .orElse(null);

        if (record != null) {
            if (record.getStatus() == KycStatus.VERIFIED) {
                throw new IllegalArgumentException("User is already verified");
            }

            throw new IllegalArgumentException("KYC submission already exists");
        }

        record = new KycRecord(
                userId,
                request.nin(),
                request.bvn());

        record = kycRepository.save(record);

        // SIMULATION ONLY:
        // This does not verify NIN/BVN with any government or identity provider.
        record.markVerified();

        return new KycResponse(
                record.getUserId(),
                record.getStatus(),
                record.getSubmittedAt(),
                record.getVerifiedAt());
    }

    public KycResponse getKycStatus(Long userId) {

        KycRecord record = kycRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("KYC record not found"));

        return new KycResponse(
                record.getUserId(),
                record.getStatus(),
                record.getSubmittedAt(),
                record.getVerifiedAt());
    }

    public boolean isVerified(Long userId) {

        return kycRepository.findByUserId(userId)
                .map(record -> record.getStatus() == KycStatus.VERIFIED)
                .orElse(false);
    }
}
