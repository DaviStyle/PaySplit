package com.paysplit.kyc.provider;

import com.paysplit.kyc.IdType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * SIMULATED verification, for local development and automated tests only. It never calls a real provider and
 * is only loaded when KYC_PROVIDER=sandbox. Deployments use the Dojah adapter.
 * Rules: identity numbers starting with "0" are "not found"; a selfie string containing "nomatch" fails.
 */
@Component
@ConditionalOnProperty(name = "paysplit.kyc.provider", havingValue = "sandbox")
public class SandboxVerificationProvider implements VerificationProvider {

    @Override
    public String name() {
        return "sandbox";
    }

    @Override
    public boolean supports(String country) {
        return true;
    }

    @Override
    public IdentityResult verifyIdentity(IdType type, String idNumber) {
        if (idNumber.startsWith("0")) {
            return new IdentityResult(Outcome.NOT_FOUND, null, null, "sandbox-" + UUID.randomUUID(), "Identity number not found");
        }
        return new IdentityResult(Outcome.MATCH, "Test", "User", "sandbox-" + UUID.randomUUID(), null);
    }

    @Override
    public SelfieResult verifySelfie(IdType type, String idNumber, String selfieBase64, int threshold) {
        boolean match = !selfieBase64.contains("nomatch");
        return new SelfieResult(match ? Outcome.MATCH : Outcome.NO_MATCH, match ? 99.0 : 12.0,
                "sandbox-" + UUID.randomUUID(), match ? null : "Selfie did not match the photo on record");
    }
}
