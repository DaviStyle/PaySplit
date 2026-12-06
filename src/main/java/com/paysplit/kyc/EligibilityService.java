package com.paysplit.kyc;

import com.paysplit.common.ApiException;
import com.paysplit.config.PaySplitProperties;
import org.springframework.stereotype.Service;

/**
 * The single gate for money movement. Every restricted action calls this on the server,
 * so a client cannot bypass KYC by calling the API directly.
 *
 * Tiers: UNVERIFIED can configure wallets, beneficiaries and draft rules but move nothing;
 * VERIFIED can move money within the per-transfer and daily limits.
 */
@Service
public class EligibilityService {

    public enum Tier { UNVERIFIED, VERIFIED }

    private final KycRepository kyc;
    private final PaySplitProperties props;

    public EligibilityService(KycRepository kyc, PaySplitProperties props) {
        this.kyc = kyc;
        this.props = props;
    }

    public Tier tier(Long userId) {
        return kyc.findByUserId(userId).filter(KycRecord::isApproved).isPresent() ? Tier.VERIFIED : Tier.UNVERIFIED;
    }

    public boolean isVerified(Long userId) {
        return tier(userId) == Tier.VERIFIED;
    }

    public void requireVerified(Long userId) {
        if (!isVerified(userId)) {
            throw ApiException.forbidden("KYC_REQUIRED",
                    "Complete identity verification to activate rules and move money");
        }
    }

    public long singleTransferLimit(Long userId) {
        return isVerified(userId) ? props.limits().verifiedSingleTransfer() : 0;
    }

    public long dailyOutflowLimit(Long userId) {
        return isVerified(userId) ? props.limits().verifiedDailyOutflow() : 0;
    }
}
