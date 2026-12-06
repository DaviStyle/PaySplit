package com.paysplit.webhook;

import com.paysplit.payment.PaymentProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/webhooks")
@SecurityRequirements
@Tag(name = "Webhooks", description = "Provider callbacks. Authenticated by HMAC signature, not by user token.")
public class WebhookController {

    private static final Logger log = LoggerFactory.getLogger(WebhookController.class);

    private final PaymentProvider provider;
    private final WebhookService service;

    public WebhookController(PaymentProvider provider, WebhookService service) {
        this.provider = provider;
        this.service = service;
    }

    @PostMapping("/paystack")
    @Operation(summary = "Paystack webhook (x-paystack-signature = HMAC-SHA512 of the raw body)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
            description = "Accepted. status is PROCESSED, DUPLICATE, IGNORED or REJECTED (verification mismatch)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Invalid signature",
            content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = WebhookAck.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Processing failed; Paystack retries (safe: idempotent)",
            content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = WebhookAck.class)))
    public ResponseEntity<WebhookAck> paystack(
            @RequestHeader(value = "x-paystack-signature", required = false) String signature,
            @RequestBody String rawBody) {
        if (!provider.verifyWebhookSignature(rawBody, signature)) {
            return ResponseEntity.status(401).body(new WebhookAck("invalid signature"));
        }
        try {
            return ResponseEntity.ok(new WebhookAck(service.handle(rawBody).name()));
        } catch (DataIntegrityViolationException concurrentDuplicate) {
            // The same event was being processed by a parallel delivery; unique keys kept the data correct.
            return ResponseEntity.ok(new WebhookAck("DUPLICATE"));
        } catch (Exception e) {
            // 5xx makes Paystack retry later, which is safe because processing is idempotent.
            log.error("Webhook processing failed: {}", e.getClass().getSimpleName(), e);
            return ResponseEntity.status(500).body(new WebhookAck("error"));
        }
    }

    public record WebhookAck(String status) {}
}
