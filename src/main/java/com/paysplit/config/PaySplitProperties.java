package com.paysplit.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Typed view of the {@code paysplit.*} settings in application.properties. */
@ConfigurationProperties(prefix = "paysplit")
public record PaySplitProperties(
        String publicBaseUrl,
        String defaultCurrency,
        String defaultTimezone,
        Auth auth,
        Security security,
        Admin admin,
        RateLimit rateLimit,
        Limits limits,
        Payments payments,
        Kyc kyc,
        Email email,
        Payouts payouts) {

    public record Auth(String jwtSecret, Duration accessTokenTtl, Duration refreshTokenTtl, Duration codeTtl) {}

    public record Security(String dataKey) {}

    public record Admin(String email, String password) {}

    public record RateLimit(int authPerMinute, int sensitivePerMinute) {}

    /** Tiered limits in minor units. Unverified users have an implicit limit of zero. */
    public record Limits(long verifiedSingleTransfer, long verifiedDailyOutflow) {}

    public record Payments(String provider) {}

    public record Kyc(String provider, boolean requireNameMatch, int selfieThreshold) {}

    public record Email(String provider, String from) {}

    public record Payouts(int maxAttempts) {}
}
