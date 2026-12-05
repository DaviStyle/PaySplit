package com.paysplit.kyc;

import java.time.LocalDateTime;

public record KycResponse(
        Long userId,
        KycStatus status,
        LocalDateTime submittedAt,
        LocalDateTime verifiedAt) {
}
