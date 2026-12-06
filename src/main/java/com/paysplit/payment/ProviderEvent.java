package com.paysplit.payment;

/** A provider webhook mapped to our own vocabulary, so no business code reads vendor JSON. */
public sealed interface ProviderEvent {

    String type();

    record PayinReceived(String type, String providerReference, String customerCode, long amount, String currency)
            implements ProviderEvent {}

    record TransferUpdate(String type, String reference, PaymentProvider.TransferState state, String reason)
            implements ProviderEvent {}

    record VirtualAccountAssigned(String type, String customerCode, String accountNumber, String accountName,
                                  String bankName) implements ProviderEvent {}

    record VirtualAccountFailed(String type, String customerCode, String reason) implements ProviderEvent {}

    record Ignored(String type) implements ProviderEvent {}
}
