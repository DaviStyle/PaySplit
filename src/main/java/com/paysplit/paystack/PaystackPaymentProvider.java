package com.paysplit.paystack;

import com.paysplit.payment.PaymentProvider;
import com.paysplit.payment.ProviderEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Paystack adapter (test mode). Covers dedicated virtual accounts (salary collection), transfer recipients,
 * transfers with our own idempotent reference, verification calls and webhook parsing.
 * Only this class knows Paystack's JSON; everything else sees the normalised {@link PaymentProvider} types.
 */
@Component
@ConditionalOnProperty(name = "paysplit.payments.provider", havingValue = "paystack", matchIfMissing = true)
public class PaystackPaymentProvider implements PaymentProvider {

    private static final Logger log = LoggerFactory.getLogger(PaystackPaymentProvider.class);

    private final RestClient client;
    private final String secretKey;
    private final String preferredBank;
    private final ObjectMapper mapper;

    public PaystackPaymentProvider(RestClient.Builder builder, ObjectMapper mapper,
                                   @Value("${paystack.base-url}") String baseUrl,
                                   @Value("${paystack.secret-key}") String secretKey,
                                   @Value("${paystack.preferred-bank}") String preferredBank) {
        if (secretKey == null || secretKey.isBlank()) {
            throw new IllegalStateException("PAYSTACK_SECRET_KEY is required when PAYMENTS_PROVIDER=paystack");
        }
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(5_000);
        rf.setReadTimeout(20_000);
        this.client = builder.baseUrl(baseUrl)
                .requestFactory(rf)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + secretKey)
                .build();
        this.secretKey = secretKey;
        this.preferredBank = preferredBank;
        this.mapper = mapper;
    }

    @Override
    public String name() {
        return "paystack";
    }

    @Override
    public VirtualAccountResult createVirtualAccount(VirtualAccountRequest req) {
        try {
            Map<String, Object> customer = new HashMap<>();
            customer.put("email", req.email());
            customer.put("first_name", req.firstName());
            customer.put("last_name", req.lastName());
            if (req.phone() != null) customer.put("phone", req.phone());
            customer.put("metadata", Map.of("paysplit_user_id", req.userId()));
            JsonNode c = post("/customer", customer);
            String customerCode = c.path("data").path("customer_code").asString();

            JsonNode dva = post("/dedicated_account", Map.of("customer", customerCode, "preferred_bank", preferredBank));
            JsonNode d = dva.path("data");
            String number = d.path("account_number").asString(null);
            if (number == null || number.isBlank()) {
                // Paystack may assign asynchronously; the dedicatedaccount.assign.success webhook completes it.
                return new VirtualAccountResult(false, customerCode, null, null, null, "Assignment pending");
            }
            return new VirtualAccountResult(true, customerCode, number, d.path("account_name").asString(null),
                    d.path("bank").path("name").asString(null), null);
        } catch (RestClientResponseException e) {
            String msg = providerMessage(e);
            log.warn("Paystack virtual account creation failed: {} {}", e.getStatusCode(), msg);
            return new VirtualAccountResult(false, null, null, null, null, msg);
        }
    }

    @Override
    public String resolveAccountName(String accountNumber, String bankCode) {
        try {
            JsonNode r = client.get().uri(u -> u.path("/bank/resolve").queryParam("account_number", accountNumber)
                    .queryParam("bank_code", bankCode).build()).retrieve().body(JsonNode.class);
            return r == null ? null : r.path("data").path("account_name").asString(null);
        } catch (RestClientResponseException e) {
            return null; // test mode often cannot resolve; the recipient call is the real validation
        }
    }

    @Override
    public String createRecipient(String name, String accountNumber, String bankCode, String currency) {
        JsonNode r = post("/transferrecipient", Map.of("type", "nuban", "name", name, "account_number", accountNumber,
                "bank_code", bankCode, "currency", currency));
        return r.path("data").path("recipient_code").asString();
    }

    @Override
    public TransferResult initiateTransfer(TransferCommand cmd) {
        try {
            JsonNode r = post("/transfer", Map.of("source", "balance", "amount", cmd.amount(), "currency", cmd.currency(),
                    "recipient", cmd.recipientCode(), "reference", cmd.reference(), "reason", cmd.reason()));
            JsonNode d = r.path("data");
            return new TransferResult(mapTransferStatus(d.path("status").asString("")), false,
                    d.path("transfer_code").asString(null), r.path("message").asString(null));
        } catch (HttpClientErrorException e) {
            String msg = providerMessage(e);
            if (msg != null && msg.toLowerCase(Locale.ROOT).contains("duplicate")) {
                // Same reference already sent (e.g. our previous attempt timed out after Paystack accepted it).
                return fetchTransfer(cmd.reference());
            }
            if (e.getStatusCode().value() == 429) {
                return new TransferResult(TransferState.PENDING, true, null, "Rate limited by provider");
            }
            return new TransferResult(TransferState.FAILED, false, null, msg);
        } catch (HttpServerErrorException | ResourceAccessException e) {
            // Timeout or 5xx: we do not know if Paystack accepted it. Retrying with the SAME reference is safe.
            return new TransferResult(TransferState.PENDING, true, null, "Provider unreachable: " + e.getClass().getSimpleName());
        }
    }

    @Override
    public TransferResult fetchTransfer(String reference) {
        try {
            JsonNode r = client.get().uri("/transfer/verify/{ref}", reference).retrieve().body(JsonNode.class);
            JsonNode d = r == null ? null : r.path("data");
            if (d == null || d.isMissingNode()) return new TransferResult(TransferState.NOT_FOUND, true, null, null);
            return new TransferResult(mapTransferStatus(d.path("status").asString("")), false,
                    d.path("transfer_code").asString(null), d.path("reason").asString(null));
        } catch (HttpClientErrorException.NotFound | HttpClientErrorException.BadRequest e) {
            return new TransferResult(TransferState.NOT_FOUND, false, null, providerMessage(e));
        } catch (RestClientResponseException | ResourceAccessException e) {
            return new TransferResult(TransferState.PENDING, true, null, "Provider unreachable");
        }
    }

    @Override
    public PayinVerification verifyPayin(String providerReference) {
        JsonNode r = client.get().uri("/transaction/verify/{ref}", providerReference).retrieve().body(JsonNode.class);
        JsonNode d = r == null ? null : r.path("data");
        if (d == null || d.isMissingNode()) return new PayinVerification(false, 0, null, null, null);
        return new PayinVerification("success".equals(d.path("status").asString()), d.path("amount").asLong(),
                d.path("currency").asString(null), d.path("customer").path("customer_code").asString(null),
                d.path("channel").asString(null));
    }

    /** HMAC-SHA512 of the raw body with our secret key, compared in constant time. */
    @Override
    public boolean verifyWebhookSignature(String rawBody, String signature) {
        if (rawBody == null || signature == null) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            String expected = HexFormat.of().formatHex(mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    signature.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public ProviderEvent parseWebhook(String rawBody) {
        JsonNode root = mapper.readTree(rawBody);
        String event = root.path("event").asString("");
        JsonNode d = root.path("data");
        return switch (event) {
            case "charge.success" -> "dedicated_nuban".equals(d.path("channel").asString())
                    ? new ProviderEvent.PayinReceived(event, d.path("reference").asString(),
                            d.path("customer").path("customer_code").asString(null), d.path("amount").asLong(),
                            d.path("currency").asString("NGN"))
                    : new ProviderEvent.Ignored(event);
            case "transfer.success" -> new ProviderEvent.TransferUpdate(event, d.path("reference").asString(),
                    TransferState.SUCCESS, null);
            case "transfer.failed" -> new ProviderEvent.TransferUpdate(event, d.path("reference").asString(),
                    TransferState.FAILED, d.path("reason").asString(null));
            case "transfer.reversed" -> new ProviderEvent.TransferUpdate(event, d.path("reference").asString(),
                    TransferState.REVERSED, d.path("reason").asString(null));
            case "dedicatedaccount.assign.success" -> new ProviderEvent.VirtualAccountAssigned(event,
                    d.path("customer").path("customer_code").asString(null),
                    d.path("dedicated_account").path("account_number").asString(null),
                    d.path("dedicated_account").path("account_name").asString(null),
                    d.path("dedicated_account").path("bank").path("name").asString(null));
            case "dedicatedaccount.assign.failed" -> new ProviderEvent.VirtualAccountFailed(event,
                    d.path("customer").path("customer_code").asString(null), "Provider could not assign an account");
            default -> new ProviderEvent.Ignored(event);
        };
    }

    @Override
    public List<Bank> listBanks() {
        JsonNode r = client.get().uri(u -> u.path("/bank").queryParam("country", "nigeria").queryParam("perPage", 200).build())
                .retrieve().body(JsonNode.class);
        List<Bank> banks = new ArrayList<>();
        if (r != null) r.path("data").forEach(b -> banks.add(new Bank(b.path("name").asString(), b.path("code").asString())));
        return banks;
    }

    private JsonNode post(String path, Object body) {
        return client.post().uri(path).contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(JsonNode.class);
    }

    private static TransferState mapTransferStatus(String status) {
        return switch (status.toLowerCase(Locale.ROOT)) {
            case "success" -> TransferState.SUCCESS;
            case "failed", "abandoned", "rejected", "blocked" -> TransferState.FAILED;
            case "reversed" -> TransferState.REVERSED;
            default -> TransferState.PENDING; // pending, otp, received, queued, processing
        };
    }

    private String providerMessage(RestClientResponseException e) {
        try {
            return mapper.readTree(e.getResponseBodyAsString()).path("message").asString(e.getStatusText());
        } catch (Exception ignored) {
            return e.getStatusText();
        }
    }
}
