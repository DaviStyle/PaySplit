package com.paysplit.allocation;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/webhooks")
public class SalaryWebhookController {

    private final SalaryProcessingService salaryProcessingService;

    public SalaryWebhookController(
            SalaryProcessingService salaryProcessingService) {
        this.salaryProcessingService = salaryProcessingService;
    }

    @PostMapping("/salary")
    public AllocationResult receiveSalary(
            @Valid @RequestBody SalaryWebhookRequest request) {

        return salaryProcessingService.processSalary(
                request.amount(),
                "webhook-" + request.eventId(),
                request.eventId());
    }
}