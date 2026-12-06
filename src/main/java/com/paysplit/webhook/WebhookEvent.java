package com.paysplit.webhook;

import jakarta.persistence.*;

import java.time.Instant;

/** Every verified webhook we processed, keyed by a hash of its body, so an exact redelivery is a no-op. */
@Entity
@Table(name = "webhook_events")
public class WebhookEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String provider;
    @Column(nullable = false)
    private String eventType;
    @Column(nullable = false)
    private String payloadHash;
    @Column(nullable = false)
    private String status;
    @Column(nullable = false)
    private Instant receivedAt;

    protected WebhookEvent() {
    }

    public WebhookEvent(String provider, String eventType, String payloadHash, String status, Instant receivedAt) {
        this.provider = provider;
        this.eventType = eventType;
        this.payloadHash = payloadHash;
        this.status = status;
        this.receivedAt = receivedAt;
    }

    public void setStatus(String status) { this.status = status; }
}
