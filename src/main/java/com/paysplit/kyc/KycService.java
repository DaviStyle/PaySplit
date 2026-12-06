package com.paysplit.kyc;

import com.paysplit.audit.AuditService;
import com.paysplit.common.ApiException;
import com.paysplit.config.PaySplitProperties;
import com.paysplit.kyc.KycDtos.*;
import com.paysplit.kyc.provider.VerificationProvider;
import com.paysplit.kyc.provider.VerificationProvider.Outcome;
import com.paysplit.kyc.provider.VerificationProviderRouter;
import com.paysplit.notification.NotificationService;
import com.paysplit.notification.NotificationType;
import com.paysplit.security.DataProtector;
import com.paysplit.user.User;
import com.paysplit.user.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

/**
 * Two-step KYC: (1) identity number lookup, (2) selfie liveness / face match against the ID photo.
 * Status is APPROVED only when both pass. The provider is chosen by the user's country.
 */
@Service
public class KycService {

    private final KycRepository repository;
    private final UserRepository users;
    private final VerificationProviderRouter router;
    private final DataProtector protector;
    private final NotificationService notifications;
    private final AuditService audit;
    private final ApplicationEventPublisher events;
    private final PaySplitProperties props;
    private final Clock clock;

    public KycService(KycRepository repository, UserRepository users, VerificationProviderRouter router,
                      DataProtector protector, NotificationService notifications, AuditService audit,
                      ApplicationEventPublisher events, PaySplitProperties props, Clock clock) {
        this.repository = repository;
        this.users = users;
        this.router = router;
        this.protector = protector;
        this.notifications = notifications;
        this.audit = audit;
        this.events = events;
        this.props = props;
        this.clock = clock;
    }

    @Transactional
    public KycView status(Long userId) {
        User user = users.findById(userId).orElseThrow();
        return KycView.from(recordFor(user));
    }

    @Transactional(noRollbackFor = ApiException.class)
    public KycView submitIdentity(Long userId, IdentityRequest req) {
        User user = users.findById(userId).orElseThrow();
        requireProfile(user);
        KycRecord record = recordFor(user);
        if (record.isApproved()) {
            throw ApiException.conflict("KYC_ALREADY_APPROVED", "Your identity is already verified");
        }
        guardAttempts(record);
        String idHash = protector.hmac("ID:" + req.idType() + ":" + req.idNumber());
        if (repository.existsByIdHashAndUserIdNot(idHash, userId)) {
            throw ApiException.conflict("KYC_ID_IN_USE", "This identity number is already linked to another account");
        }

        VerificationProvider provider = router.forCountry(user.getCountry());
        record.countAttempt();
        var result = provider.verifyIdentity(req.idType(), req.idNumber());
        Instant now = Instant.now(clock);
        switch (result.outcome()) {
            case MATCH -> {
                if (props.kyc().requireNameMatch() && !namesMatch(user, result.firstName(), result.lastName())) {
                    record.actionRequired("The name on your " + req.idType() + " does not match your profile name", now);
                    audit.record(userId, "KYC_IDENTITY_NAME_MISMATCH", "KYC", record.getId(), provider.name());
                } else {
                    record.identityVerified(req.idType(), idHash, last4(req.idNumber()), provider.name(),
                            result.providerReference(), now);
                    audit.record(userId, "KYC_IDENTITY_VERIFIED", "KYC", record.getId(), provider.name());
                }
            }
            case NOT_FOUND, NO_MATCH -> {
                record.actionRequired("We could not verify that " + req.idType() + ". Check the number and try again.", now);
                audit.record(userId, "KYC_IDENTITY_FAILED", "KYC", record.getId(), provider.name());
            }
            case PROVIDER_ERROR -> throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "KYC_PROVIDER_UNAVAILABLE",
                    "Verification is temporarily unavailable. Please try again shortly.");
        }
        notifyIfActionRequired(record);
        return KycView.from(record);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public KycView submitLiveness(Long userId, LivenessRequest req) {
        User user = users.findById(userId).orElseThrow();
        KycRecord record = recordFor(user);
        if (record.isApproved()) {
            throw ApiException.conflict("KYC_ALREADY_APPROVED", "Your identity is already verified");
        }
        if (record.getIdentityVerifiedAt() == null) {
            throw ApiException.unprocessable("KYC_IDENTITY_FIRST", "Verify your BVN or NIN before the selfie check");
        }
        guardAttempts(record);
        String idHash = protector.hmac("ID:" + record.getIdType() + ":" + req.idNumber());
        if (!idHash.equals(record.getIdHash())) {
            throw ApiException.badRequest("KYC_ID_MISMATCH", "Use the same " + record.getIdType() + " you verified earlier");
        }

        VerificationProvider provider = router.forCountry(record.getCountry());
        record.countAttempt();
        var result = provider.verifySelfie(record.getIdType(), req.idNumber(), req.selfieImage(),
                props.kyc().selfieThreshold());
        Instant now = Instant.now(clock);
        switch (result.outcome()) {
            case MATCH -> {
                record.livenessPassed(result.providerReference(), now);
                audit.record(userId, "KYC_APPROVED", "KYC", record.getId(), provider.name());
                notifications.notify(userId, NotificationType.VERIFICATION_APPROVED, "Identity verified",
                        "Your identity is verified. Your salary account is being set up and you can now activate split rules.", true);
                events.publishEvent(new KycApprovedEvent(userId));
            }
            case NO_MATCH, NOT_FOUND -> {
                if (record.getAttempts() >= KycRecord.MAX_ATTEMPTS) {
                    record.reject("Too many failed verification attempts", now);
                    notifications.notify(userId, NotificationType.VERIFICATION_REJECTED, "Verification unsuccessful",
                            "We could not verify your identity after several attempts. Please contact support.", true);
                } else {
                    record.actionRequired(result.message(), now);
                    notifyIfActionRequired(record);
                }
                audit.record(userId, "KYC_LIVENESS_FAILED", "KYC", record.getId(), provider.name());
            }
            case PROVIDER_ERROR -> throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "KYC_PROVIDER_UNAVAILABLE",
                    "Verification is temporarily unavailable. Please try again shortly.");
        }
        return KycView.from(record);
    }

    private KycRecord recordFor(User user) {
        return repository.findByUserId(user.getId()).orElseGet(() -> repository.save(
                new KycRecord(user.getId(), user.getCountry() == null ? "NG" : user.getCountry(), Instant.now(clock))));
    }

    private void notifyIfActionRequired(KycRecord record) {
        if (record.getStatus() == KycStatus.ACTION_REQUIRED) {
            notifications.notify(record.getUserId(), NotificationType.VERIFICATION_ACTION_REQUIRED,
                    "Verification needs attention", record.getFailureReason(), true);
        }
    }

    private void guardAttempts(KycRecord record) {
        if (record.getStatus() == KycStatus.REJECTED) {
            throw ApiException.forbidden("KYC_REJECTED", "Verification was rejected. Please contact support.");
        }
        if (record.getAttempts() >= KycRecord.MAX_ATTEMPTS * 2) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "KYC_TOO_MANY_ATTEMPTS", "Too many verification attempts");
        }
    }

    private static void requireProfile(User user) {
        if (user.getCountry() == null || user.getPhone() == null) {
            throw ApiException.unprocessable("PROFILE_INCOMPLETE", "Set your country and phone number before verification");
        }
    }

    static boolean namesMatch(User user, String first, String last) {
        if (first == null || last == null) return false;
        String a1 = norm(user.getFirstName()), a2 = norm(user.getLastName());
        String b1 = norm(first), b2 = norm(last);
        return (a1.equals(b1) && a2.equals(b2)) || (a1.equals(b2) && a2.equals(b1));
    }

    private static String norm(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replaceAll("[^A-Za-z]", "").toLowerCase(Locale.ROOT);
    }

    private static String last4(String id) {
        return id.substring(id.length() - 4);
    }
}
