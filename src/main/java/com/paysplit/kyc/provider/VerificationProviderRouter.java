package com.paysplit.kyc.provider;

import com.paysplit.common.ApiException;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Region router: picks the loaded adapter that serves the user's country.
 * Which adapters are loaded is decided by KYC_PROVIDER (dojah in deployments, sandbox locally).
 */
@Component
public class VerificationProviderRouter {

    private final List<VerificationProvider> providers;

    public VerificationProviderRouter(List<VerificationProvider> providers) {
        this.providers = providers;
    }

    public VerificationProvider forCountry(String country) {
        return providers.stream()
                .filter(p -> p.supports(country))
                .findFirst()
                .orElseThrow(() -> ApiException.unprocessable("KYC_REGION_UNSUPPORTED",
                        "Identity verification is not yet available for country " + country));
    }
}
