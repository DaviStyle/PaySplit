package com.paysplit.kyc;

/** Normalised verification status, whatever the provider. Only APPROVED unlocks money movement. */
public enum KycStatus {
    NOT_STARTED,
    IN_PROGRESS,      // identity number verified, liveness still needed
    PENDING_REVIEW,
    ACTION_REQUIRED,  // user must retry a step (e.g. selfie did not match)
    APPROVED,
    REJECTED
}
