package com.paysplit.kyc.provider;

import com.paysplit.kyc.IdType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.Map;
import java.util.UUID;

/**
 * Nigeria adapter using Dojah (sandbox: https://sandbox.dojah.io).
 * <ul>
 *   <li>Identity: GET /api/v1/kyc/nin?nin=... or GET /api/v1/kyc/bvn/full?bvn=...</li>
 *   <li>Liveness / face match: POST /api/v1/kyc/{nin|bvn}/verify with selfie_image (base64)</li>
 * </ul>
 * Auth headers: AppId and Authorization (the raw secret key). Sandbox test NIN: 70123456789, BVN: 22222222222.
 */
@Component
@ConditionalOnProperty(name = "paysplit.kyc.provider", havingValue = "dojah")
public class DojahVerificationProvider implements VerificationProvider {

    private static final Logger log = LoggerFactory.getLogger(DojahVerificationProvider.class);

    private final RestClient client;

    public DojahVerificationProvider(RestClient.Builder builder,
                                     @Value("${dojah.base-url}") String baseUrl,
                                     @Value("${dojah.app-id}") String appId,
                                     @Value("${dojah.secret-key}") String secretKey) {
        if (appId.isBlank() || secretKey.isBlank()) {
            throw new IllegalStateException("DOJAH_APP_ID and DOJAH_SECRET_KEY are required when KYC_PROVIDER=dojah");
        }
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(5_000);
        rf.setReadTimeout(20_000);
        this.client = builder.baseUrl(baseUrl)
                .requestFactory(rf)
                .defaultHeader("AppId", appId)
                .defaultHeader("Authorization", secretKey)
                .build();
    }

    @Override
    public String name() {
        return "dojah";
    }

    @Override
    public boolean supports(String country) {
        return "NG".equalsIgnoreCase(country);
    }

    @Override
    public IdentityResult verifyIdentity(IdType type, String idNumber) {
        String ref = "dojah-" + UUID.randomUUID();
        try {
            JsonNode body = type == IdType.NIN
                    ? client.get().uri(u -> u.path("/api/v1/kyc/nin").queryParam("nin", idNumber).build())
                            .retrieve().body(JsonNode.class)
                    : client.get().uri(u -> u.path("/api/v1/kyc/bvn/full").queryParam("bvn", idNumber).build())
                            .retrieve().body(JsonNode.class);
            JsonNode e = body == null ? null : body.path("entity");
            if (e == null || e.isMissingNode() || e.isEmpty()) {
                return new IdentityResult(Outcome.NOT_FOUND, null, null, ref, "Identity number not found");
            }
            return new IdentityResult(Outcome.MATCH, text(e, "first_name", "firstname"),
                    text(e, "last_name", "surname"), ref, null);
        } catch (HttpClientErrorException.NotFound | HttpClientErrorException.BadRequest e) {
            return new IdentityResult(Outcome.NOT_FOUND, null, null, ref, "Identity number not found");
        } catch (Exception e) {
            log.warn("Dojah identity lookup failed: {}", e.getClass().getSimpleName());
            return new IdentityResult(Outcome.PROVIDER_ERROR, null, null, ref, "Verification provider unavailable");
        }
    }

    @Override
    public SelfieResult verifySelfie(IdType type, String idNumber, String selfieBase64, int threshold) {
        String ref = "dojah-" + UUID.randomUUID();
        String path = type == IdType.NIN ? "/api/v1/kyc/nin/verify" : "/api/v1/kyc/bvn/verify";
        String field = type == IdType.NIN ? "nin" : "bvn";
        try {
            JsonNode body = client.post().uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(field, idNumber, "selfie_image", stripDataUri(selfieBase64), "threshold", threshold))
                    .retrieve().body(JsonNode.class);
            JsonNode sv = body == null ? null : body.path("entity").path("selfie_verification");
            if (sv == null || sv.isMissingNode()) {
                return new SelfieResult(Outcome.PROVIDER_ERROR, 0, ref, "Unexpected provider response");
            }
            double confidence = sv.path("confidence_value").asDouble(0);
            boolean match = sv.path("match").asBoolean(false);
            return new SelfieResult(match ? Outcome.MATCH : Outcome.NO_MATCH, confidence, ref,
                    match ? null : "Selfie did not match the photo on record");
        } catch (HttpClientErrorException.BadRequest e) {
            return new SelfieResult(Outcome.NO_MATCH, 0, ref, "Selfie could not be processed. Use a clear, well-lit photo of your face.");
        } catch (Exception e) {
            log.warn("Dojah selfie verification failed: {}", e.getClass().getSimpleName());
            return new SelfieResult(Outcome.PROVIDER_ERROR, 0, ref, "Verification provider unavailable");
        }
    }

    private static String text(JsonNode node, String... names) {
        for (String n : names) {
            JsonNode v = node.path(n);
            if (!v.isMissingNode() && !v.isNull() && !v.asString().isBlank()) return v.asString();
        }
        return null;
    }

    private static String stripDataUri(String b64) {
        int comma = b64.indexOf(',');
        return b64.startsWith("data:") && comma > 0 ? b64.substring(comma + 1) : b64;
    }
}
