package com.paysplit.webhook;

import com.paysplit.audit.AuditService;
import com.paysplit.common.Hashing;
import com.paysplit.payin.PayinService;
import com.paysplit.payment.PaymentProvider;
import com.paysplit.payment.ProviderEvent;
import com.paysplit.payout.PayoutService;
import com.paysplit.virtualaccount.VirtualAccount;
import com.paysplit.virtualaccount.VirtualAccountRepository;
import com.paysplit.virtualaccount.VirtualAccountService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * Handles a signature-verified provider webhook. A webhook is a hint, not proof: for pay-ins we re-verify the
 * payment with the provider's API and check amount, currency and customer against our own records before crediting.
 */
@Service
public class WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);

    public enum Outcome { PROCESSED, DUPLICATE, IGNORED, REJECTED }

    private final PaymentProvider provider;
    private final WebhookEventRepository events;
    private final VirtualAccountRepository virtualAccounts;
    private final VirtualAccountService virtualAccountService;
    private final PayinService payinService;
    private final PayoutService payoutService;
    private final AuditService audit;
    private final Clock clock;

    public WebhookService(PaymentProvider provider, WebhookEventRepository events,
                          VirtualAccountRepository virtualAccounts, VirtualAccountService virtualAccountService,
                          PayinService payinService, PayoutService payoutService, AuditService audit, Clock clock) {
        this.provider = provider;
        this.events = events;
        this.virtualAccounts = virtualAccounts;
        this.virtualAccountService = virtualAccountService;
        this.payinService = payinService;
        this.payoutService = payoutService;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public Outcome handle(String rawBody) {
        String hash = Hashing.sha256Hex(rawBody);
        if (events.existsByProviderAndPayloadHash(provider.name(), hash)) {
            return Outcome.DUPLICATE;
        }
        ProviderEvent event = provider.parseWebhook(rawBody);
        WebhookEvent record = events.save(new WebhookEvent(provider.name(), event.type(), hash, "RECEIVED", Instant.now(clock)));

        Outcome outcome = switch (event) {
            case ProviderEvent.PayinReceived p -> handlePayin(p);
            case ProviderEvent.TransferUpdate t -> payoutService.applyProviderState(t.reference(), t.state(), t.reason())
                    ? Outcome.PROCESSED : Outcome.IGNORED;
            case ProviderEvent.VirtualAccountAssigned a -> {
                virtualAccountService.onProviderEvent(a);
                yield Outcome.PROCESSED;
            }
            case ProviderEvent.VirtualAccountFailed f -> {
                virtualAccountService.onProviderEvent(f);
                yield Outcome.PROCESSED;
            }
            case ProviderEvent.Ignored ignored -> {
                log.debug("Provider event {} ignored", ignored.type());
                yield Outcome.IGNORED;
            }
        };
        record.setStatus(outcome.name());
        return outcome;
    }

    private Outcome handlePayin(ProviderEvent.PayinReceived p) {
        VirtualAccount va = p.customerCode() == null ? null
                : virtualAccounts.findByCustomerCode(p.customerCode()).orElse(null);
        if (va == null) {
            log.warn("Pay-in {} for unknown customer ignored", p.providerReference());
            return Outcome.REJECTED;
        }
        // Independent verification: never trust the webhook body alone.
        var verified = provider.verifyPayin(p.providerReference());
        boolean customerOk = verified.customerCode() == null || verified.customerCode().equals(va.getCustomerCode());
        if (!verified.successful() || verified.amount() != p.amount() || verified.currency() == null
                || !verified.currency().equals(p.currency()) || !customerOk) {
            audit.record(va.getUserId(), "PAYIN_REJECTED", "PAYIN", p.providerReference(),
                    "verification mismatch: success=" + verified.successful() + " amount=" + verified.amount() + "/" + p.amount());
            return Outcome.REJECTED;
        }
        boolean created = payinService.recordConfirmedPayin(va.getUserId(), provider.name(), p.providerReference(),
                verified.amount(), verified.currency(), "WEBHOOK");
        return created ? Outcome.PROCESSED : Outcome.DUPLICATE;
    }
}
