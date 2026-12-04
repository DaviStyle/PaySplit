package com.paysplit.beneficiary;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/v1/beneficiaries")
public class BeneficiaryController {

    private final BeneficiaryService beneficiaryService;

    public BeneficiaryController(BeneficiaryService beneficiaryService) {
        this.beneficiaryService = beneficiaryService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BeneficiaryResponse createBeneficiary(
            @Valid @RequestBody CreateBeneficiaryRequest request) {
        Beneficiary beneficiary = beneficiaryService.createBeneficiary(
                request.name(),
                request.bankName(),
                request.bankCode(),
                request.accountNumber(),
                request.currency());

        return BeneficiaryResponse.from(beneficiary);
    }

    @GetMapping
    public List<BeneficiaryResponse> getAllBeneficiaries() {
        return beneficiaryService.getAllBeneficiaries()
                .stream()
                .map(BeneficiaryResponse::from)
                .toList();
    }
}
