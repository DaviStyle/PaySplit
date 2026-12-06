package com.paysplit.kyc;

/** Published when a user's KYC becomes APPROVED (used to provision their salary account). */
public record KycApprovedEvent(Long userId) {}
