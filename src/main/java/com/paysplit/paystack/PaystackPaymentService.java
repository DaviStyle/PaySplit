package com.paysplit.paystack;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Service
public class PaystackPaymentService {

    private final PaystackConfig config;
    private final RestClient restClient;

    public PaystackPaymentService(PaystackConfig config) {
        this.config = config;
        this.restClient = RestClient.builder()
                .baseUrl(config.getBaseUrl())
                .build();
    }

    public String initializePayment(
            String email,
            long amount,
            String reference) {
        Map<String, Object> request = Map.of(
                "email", email,
                "amount", amount,
                "reference", reference,
                "currency", "NGN",
                "metadata", Map.of(
                        "purpose", "PAYSPLIT_SALARY",
                        "reference", reference));

        Map response = restClient.post()
                .uri("/transaction/initialize")
                .header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + config.getSecretKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(Map.class);

        if (response == null || !Boolean.TRUE.equals(response.get("status"))) {
            throw new RuntimeException("Paystack payment initialization failed");
        }

        Map data = (Map) response.get("data");

        return (String) data.get("authorization_url");
    }
}