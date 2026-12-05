package com.paysplit.payout;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/payouts")
public class PayoutController {

    private final PayoutService payoutService;

    public PayoutController(PayoutService payoutService) {
        this.payoutService = payoutService;
    }

    @PostMapping
    public Payout createPayout(
            @RequestParam Long beneficiaryId,
            @RequestParam Long amount) {

        return payoutService.createPayout(beneficiaryId, amount);
    }

    @GetMapping
    public List<Payout> getAllPayouts() {
        return payoutService.getAllPayouts();
    }

    @GetMapping("/beneficiary/{beneficiaryId}")
    public List<Payout> getBeneficiaryPayouts(
            @PathVariable Long beneficiaryId) {

        return payoutService.getBeneficiaryPayouts(beneficiaryId);
    }

    @PatchMapping("/{id}/complete")
    public Payout completePayout(@PathVariable Long id) {
        return payoutService.completePayout(id);
    }
}