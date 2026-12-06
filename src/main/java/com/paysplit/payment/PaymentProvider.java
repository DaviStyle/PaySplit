package com.paysplit.payment;

import java.util.List;

/**
 * Port for the payment rail. The split engine, ledger and scheduler depend only on this interface;
 * Paystack is one adapter behind it (a sandbox adapter exists for local runs and tests).
 */
public interface PaymentProvider {

    String name();

    /** Create (or fetch) the customer and a dedicated virtual account for salary collection. */
    VirtualAccountResult createVirtualAccount(VirtualAccountRequest request);

    /** Look up the registered account name for a bank account (null if the rail cannot resolve). */
    String resolveAccountName(String accountNumber, String bankCode);

    /** Register a payout destination; returns the provider's recipient code. */
    String createRecipient(String name, String accountNumber, String bankCode, String currency);

    /**
     * Send money. {@code reference} is our idempotency key: the provider must refuse a second transfer with the
     * same reference, so retrying after a timeout can never pay twice.
     */
    TransferResult initiateTransfer(TransferCommand command);

    /** Ask the provider for the authoritative state of a transfer by our reference. */
    TransferResult fetchTransfer(String reference);

    /** Independently confirm an incoming payment with the provider before crediting anyone. */
    PayinVerification verifyPayin(String providerReference);

    boolean verifyWebhookSignature(String rawBody, String signatureHeader);

    ProviderEvent parseWebhook(String rawBody);

    List<Bank> listBanks();

    record VirtualAccountRequest(Long userId, String email, String firstName, String lastName, String phone) {}

    record VirtualAccountResult(boolean active, String customerCode, String accountNumber, String accountName,
                                String bankName, String message) {}

    record TransferCommand(String reference, long amount, String currency, String recipientCode, String reason) {}

    enum TransferState { SUCCESS, PENDING, FAILED, REVERSED, NOT_FOUND }

    /** {@code retryable}: a FAILED/unknown outcome caused by a transient problem (timeout, 5xx) that is safe to retry. */
    record TransferResult(TransferState state, boolean retryable, String providerCode, String message) {}

    record PayinVerification(boolean successful, long amount, String currency, String customerCode, String channel) {}

    record Bank(String name, String code) {}
}
