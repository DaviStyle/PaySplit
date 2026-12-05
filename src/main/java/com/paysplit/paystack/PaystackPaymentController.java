package com.paysplit.paystack;

import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/paystack")
public class PaystackPaymentController {

    private final PaystackPaymentService paymentService;

    public PaystackPaymentController(PaystackPaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/initialize")
    public PaymentResponse initialize(@RequestBody PaymentRequest request) {

        String reference = "PS-" + UUID.randomUUID();

        String authorizationUrl = paymentService.initializePayment(
                request.email(),
                request.amount(),
                reference);

        return new PaymentResponse(reference, authorizationUrl);
    }

    public record PaymentRequest(String email, long amount) {
    }

    public record PaymentResponse(String reference, String authorizationUrl) {
    }
}