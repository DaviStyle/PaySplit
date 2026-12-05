package com.paysplit.allocation;

import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/salary")
public class SalaryProcessingController {

    private final SalaryProcessingService salaryProcessingService;

    public SalaryProcessingController(
            SalaryProcessingService salaryProcessingService) {
        this.salaryProcessingService = salaryProcessingService;
    }

    @PostMapping("/process")
    public AllocationResult processSalary(
            @RequestParam Long salaryAmount,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {

        return salaryProcessingService.processSalary(
                salaryAmount,
                idempotencyKey,
                "manual-" + idempotencyKey);
    }
}