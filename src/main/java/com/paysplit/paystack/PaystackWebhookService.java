package com.paysplit.paystack;

import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

@Service
public class PaystackWebhookService {

    private final PaystackConfig config;

    public PaystackWebhookService(PaystackConfig config) {
        this.config = config;
    }

    public boolean verifySignature(String payload, String signature) {

        if (payload == null || signature == null) {
            return false;
        }

        try {
            Mac mac = Mac.getInstance("HmacSHA512");

            SecretKeySpec secretKey = new SecretKeySpec(
                    config.getSecretKey().getBytes(StandardCharsets.UTF_8),
                    "HmacSHA512");

            mac.init(secretKey);

            byte[] hash = mac.doFinal(
                    payload.getBytes(StandardCharsets.UTF_8));

            String expectedSignature = HexFormat.of().formatHex(hash);

            return MessageDigest.isEqual(
                    expectedSignature.getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8));

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Unable to verify Paystack webhook signature", e);
        }
    }
}
