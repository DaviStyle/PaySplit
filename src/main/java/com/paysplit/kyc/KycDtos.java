package com.paysplit.kyc;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class KycDtos {

    private KycDtos() {
    }

    public record IdentityRequest(
            @NotNull IdType idType,
            @NotBlank @Pattern(regexp = "\\d{11}", message = "NIN and BVN are 11 digits") String idNumber) {}

    /**
     * The selfie is a base64 JPEG/PNG captured by the client's camera. The ID number is sent again because we never
     * store it in clear text; it must match the one verified in the identity step.
     */
    public record LivenessRequest(
            @NotBlank @Pattern(regexp = "\\d{11}", message = "NIN and BVN are 11 digits") String idNumber,
            @NotBlank @Size(max = 4_000_000, message = "Selfie image is too large (max ~3MB)") String selfieImage) {}

    public record KycView(KycStatus status, String country, IdType idType, String maskedId, String provider,
                          Instant identityVerifiedAt, Instant livenessVerifiedAt, Instant approvedAt,
                          String message, String nextStep, boolean canMoveMoney) {

        static KycView from(KycRecord r) {
            String next = switch (r.getStatus()) {
                case NOT_STARTED -> "Submit your BVN or NIN";
                case IN_PROGRESS -> "Take a selfie to complete the liveness check";
                case ACTION_REQUIRED -> r.getIdentityVerifiedAt() == null ? "Check your ID number and try again" : "Retake your selfie in good light";
                case PENDING_REVIEW -> "We are reviewing your verification";
                case APPROVED -> null;
                case REJECTED -> "Contact support";
            };
            return new KycView(r.getStatus(), r.getCountry(), r.getIdType(),
                    r.getIdLast4() == null ? null : "*******" + r.getIdLast4(), r.getProvider(),
                    r.getIdentityVerifiedAt(), r.getLivenessVerifiedAt(), r.getApprovedAt(), r.getFailureReason(), next,
                    r.isApproved());
        }
    }
}
