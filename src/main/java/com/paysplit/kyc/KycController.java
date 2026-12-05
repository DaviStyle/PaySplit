package com.paysplit.kyc;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/kyc")
public class KycController {

    private final KycService kycService;

    public KycController(KycService kycService) {
        this.kycService = kycService;
    }

    @PostMapping("/submit")
    public KycResponse submitKyc(
            @RequestParam Long userId,
            @Valid @RequestBody KycRequest request) {

        return kycService.submitKyc(userId, request);
    }

    @GetMapping("/status")
    public KycResponse getKycStatus(@RequestParam Long userId) {
        return kycService.getKycStatus(userId);
    }
}