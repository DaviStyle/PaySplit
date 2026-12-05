package com.paysplit.paystack;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.paysplit.allocation.SalaryProcessingService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/paystack")
public class PaystackWebhookController {

    private final PaystackWebhookService webhookService;
    private final SalaryProcessingService salaryProcessingService;
    private final ObjectMapper objectMapper;

    public PaystackWebhookController(
            PaystackWebhookService webhookService,
            SalaryProcessingService salaryProcessingService,
            ObjectMapper objectMapper) {

        this.webhookService = webhookService;
        this.salaryProcessingService = salaryProcessingService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/webhook")
    public ResponseEntity<String> handleWebhook(
            @RequestHeader(value = "x-paystack-signature", required = false) String signature,
            @RequestBody String payload) {

        // Verify webhook authenticity.
        if (!webhookService.verifySignature(payload, signature)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Invalid Paystack signature");
        }

        try {
            JsonNode root = objectMapper.readTree(payload);

            String event = root.path("event").asString();

            // Ignore events we do not process.
            if (!"charge.success".equals(event)) {
                return ResponseEntity.ok("Event ignored");
            }

            JsonNode data = root.path("data");

            String reference = data.path("reference").asString();
            long amount = data.path("amount").asLong();
            String status = data.path("status").asString();

            // Only process successful transactions.
            if (!"success".equalsIgnoreCase(status)) {
                return ResponseEntity.ok("Payment not successful");
            }

            // Only payments explicitly designated as PaySplit salary.
            JsonNode metadata = data.path("metadata");

            if (!"PAYSPLIT_SALARY".equals(
                    metadata.path("purpose").asString())) {

                return ResponseEntity.ok("Not a PaySplit salary payment");
            }

            if (reference.isBlank() || amount <= 0) {
                return ResponseEntity.badRequest()
                        .body("Invalid payment details");
            }

            // Paystack amounts are in kobo.
            salaryProcessingService.processSalary(
                    amount,
                    "PAYSTACK-" + reference,
                    reference);

            return ResponseEntity.ok("Salary processed");

        } catch (Exception e) {

            // Returning an error allows Paystack to retry delivery.
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Webhook processing failed");
        }
    }
}