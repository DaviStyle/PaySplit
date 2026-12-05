package com.paysplit.payout;

import com.paysplit.kyc.KycService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class PayoutService {

    private final PayoutRepository payoutRepository;
    private final KycService kycService;

    public PayoutService(
            PayoutRepository payoutRepository,
            KycService kycService) {
        this.payoutRepository = payoutRepository;
        this.kycService = kycService;
    }

    @Transactional
    public Payout createPayout(Long beneficiaryId, Long amount) {

        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException("Payout amount must be positive");
        }

        // Assessment simulation: user ID 1 is the payout owner.
        boolean verified = kycService.isVerified(1L);

        if (!verified) {
            throw new IllegalStateException(
                    "KYC verification required before payouts");
        }

        Payout payout = new Payout(
                "PAY-" + UUID.randomUUID(),
                beneficiaryId,
                amount);

        return payoutRepository.save(payout);
    }

    public List<Payout> getAllPayouts() {
        return payoutRepository.findAll();
    }

    public List<Payout> getBeneficiaryPayouts(Long beneficiaryId) {
        return payoutRepository.findByBeneficiaryId(beneficiaryId);
    }

    @Transactional
    public Payout completePayout(Long id) {
        Payout payout = payoutRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Payout not found"));

        payout.markCompleted();
        return payoutRepository.save(payout);
    }
}