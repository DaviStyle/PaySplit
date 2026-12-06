package com.paysplit.notification.email;

import com.paysplit.config.PaySplitProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/** Sends email through Resend's HTTP API (free tier: 3,000 emails/month). */
@Component
@ConditionalOnProperty(name = "paysplit.email.provider", havingValue = "resend")
public class ResendEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(ResendEmailSender.class);

    private final RestClient client;
    private final String from;

    public ResendEmailSender(RestClient.Builder builder, PaySplitProperties props,
                             @Value("${resend.api-key}") String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("RESEND_API_KEY is required when EMAIL_PROVIDER=resend");
        }
        this.from = props.email().from();
        this.client = builder.baseUrl("https://api.resend.com")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .build();
    }

    @Override
    public void send(String to, String subject, String textBody) {
        try {
            client.post().uri("/emails")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("from", from, "to", List.of(to), "subject", subject, "text", textBody))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            // Email is best-effort: the in-app notification is already stored. Do not log the address.
            log.warn("Email delivery failed for subject \"{}\": {}", subject, e.getMessage());
        }
    }
}
