package com.paysplit.payment;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * SIMULATED payment rail for local runs and automated tests (PAYMENTS_PROVIDER=sandbox). Never used in a deployment.
 * Behaviour can be steered from tests: account numbers ending in 9999 fail permanently, ending in 8888 time out
 * twice and then succeed, ending in 7777 stay pending until a webhook arrives.
 */
@Component
@ConditionalOnProperty(name = "paysplit.payments.provider", havingValue = "sandbox")
public class SandboxPaymentProvider implements PaymentProvider {

    public static final String WEBHOOK_SECRET = "sandbox-webhook-secret";

    private final Map<String, TransferState> transfers = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> attemptsByReference = new ConcurrentHashMap<>();
    private final Map<String, Long> payins = new ConcurrentHashMap<>();
    private final AtomicInteger transferCalls = new AtomicInteger();
    private final ObjectMapper mapper;

    public SandboxPaymentProvider(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public String name() {
        return "sandbox";
    }

    @Override
    public VirtualAccountResult createVirtualAccount(VirtualAccountRequest req) {
        return new VirtualAccountResult(true, "CUS_sandbox_" + req.userId(), String.format("99%08d", req.userId()),
                "PAYSPLIT/" + req.firstName() + " " + req.lastName(), "Sandbox Bank", null);
    }

    @Override
    public String resolveAccountName(String accountNumber, String bankCode) {
        return "SANDBOX ACCOUNT " + accountNumber.substring(accountNumber.length() - 4);
    }

    @Override
    public String createRecipient(String name, String accountNumber, String bankCode, String currency) {
        return "RCP_sandbox_" + accountNumber;
    }

    @Override
    public TransferResult initiateTransfer(TransferCommand cmd) {
        transferCalls.incrementAndGet();
        if (transfers.containsKey(cmd.reference())) {
            return new TransferResult(transfers.get(cmd.reference()), false, "TRF_" + cmd.reference(), "duplicate reference");
        }
        String acct = cmd.recipientCode();
        if (acct.endsWith("9999")) {
            transfers.put(cmd.reference(), TransferState.FAILED);
            return new TransferResult(TransferState.FAILED, false, null, "Account is invalid");
        }
        if (acct.endsWith("8888") && attemptsByReference.computeIfAbsent(cmd.reference(), k -> new AtomicInteger()).incrementAndGet() <= 2) {
            return new TransferResult(TransferState.PENDING, true, null, "Provider unreachable: timeout");
        }
        TransferState state = acct.endsWith("7777") ? TransferState.PENDING : TransferState.SUCCESS;
        transfers.put(cmd.reference(), state);
        return new TransferResult(state, false, "TRF_" + cmd.reference(), null);
    }

    @Override
    public TransferResult fetchTransfer(String reference) {
        TransferState s = transfers.get(reference);
        return s == null ? new TransferResult(TransferState.NOT_FOUND, false, null, null)
                : new TransferResult(s, false, "TRF_" + reference, null);
    }

    /** Test hook: what the provider would report (used to simulate a webhook or a reconciliation mismatch). */
    public void setTransferState(String reference, TransferState state) {
        transfers.put(reference, state);
    }

    public int transferCalls() {
        return transferCalls.get();
    }

    /** Admin/test hook: register a pay-in that verifyPayin will confirm. */
    public void registerPayin(String reference, long amount) {
        payins.put(reference, amount);
    }

    @Override
    public PayinVerification verifyPayin(String providerReference) {
        Long amount = payins.get(providerReference);
        return amount == null ? new PayinVerification(false, 0, null, null, null)
                : new PayinVerification(true, amount, "NGN", null, "dedicated_nuban");
    }

    @Override
    public boolean verifyWebhookSignature(String rawBody, String signatureHeader) {
        return WEBHOOK_SECRET.equals(signatureHeader);
    }

    @Override
    public ProviderEvent parseWebhook(String rawBody) {
        JsonNode root = mapper.readTree(rawBody);
        String event = root.path("event").asString("");
        JsonNode d = root.path("data");
        return switch (event) {
            case "charge.success" -> new ProviderEvent.PayinReceived(event, d.path("reference").asString(),
                    d.path("customer_code").asString(), d.path("amount").asLong(), d.path("currency").asString("NGN"));
            case "transfer.success" -> new ProviderEvent.TransferUpdate(event, d.path("reference").asString(), TransferState.SUCCESS, null);
            case "transfer.failed" -> new ProviderEvent.TransferUpdate(event, d.path("reference").asString(), TransferState.FAILED, "failed");
            case "transfer.reversed" -> new ProviderEvent.TransferUpdate(event, d.path("reference").asString(), TransferState.REVERSED, "reversed");
            default -> new ProviderEvent.Ignored(event);
        };
    }

    @Override
    public List<Bank> listBanks() {
        return List.of(new Bank("Sandbox Bank", "001"), new Bank("Zenith Bank", "057"));
    }
}
