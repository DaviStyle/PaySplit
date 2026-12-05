package com.paysplit.payout;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class PayoutService {

    private final PayoutRepository payoutRepository;

    public PayoutService(PayoutRepository payoutRepository) {
        this.payoutRepository = payoutRepository;
    }

    @Transactional
    public Payout createPayout(Long beneficiaryId, Long amount) {

        if (beneficiaryId == null || beneficiaryId <= 0) {
            throw new IllegalArgumentException("Invalid beneficiary ID");
        }

        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException("Payout amount must be positive");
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
