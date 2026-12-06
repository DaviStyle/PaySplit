package com.paysplit.kyc.provider;

import com.paysplit.kyc.IdType;

/**
 * Port for identity verification. The KYC service, split engine and ledger only know this interface;
 * each vendor (Dojah for Nigeria, a global vendor elsewhere) is one adapter behind it.
 */
public interface VerificationProvider {

    /** Stable adapter name stored on the KYC record, e.g. "dojah". */
    String name();

    /** Whether this adapter serves users from the given ISO country code. */
    boolean supports(String country);

    /** Look up the identity number with the provider and return the registered name. */
    IdentityResult verifyIdentity(IdType type, String idNumber);

    /** Compare a live selfie against the photo registered for the identity number. */
    SelfieResult verifySelfie(IdType type, String idNumber, String selfieBase64, int threshold);

    record IdentityResult(Outcome outcome, String firstName, String lastName, String providerReference, String message) {}

    record SelfieResult(Outcome outcome, double confidence, String providerReference, String message) {}

    /** Normalised provider outcome. */
    enum Outcome { MATCH, NO_MATCH, NOT_FOUND, PROVIDER_ERROR }
}
