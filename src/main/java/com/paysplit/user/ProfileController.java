package com.paysplit.user;

import com.paysplit.audit.AuditService;
import com.paysplit.common.ApiException;
import com.paysplit.kyc.KycRepository;
import com.paysplit.security.CurrentUser;
import com.paysplit.transaction.TransactionRepository;
import com.paysplit.user.ProfileDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "Profile", description = "My profile, country/phone setup, expected salary date, data export")
public class ProfileController {

    private final UserRepository users;
    private final KycRepository kyc;
    private final TransactionRepository transactions;
    private final AuditService audit;
    private final Clock clock;

    public ProfileController(UserRepository users, KycRepository kyc, TransactionRepository transactions,
                             AuditService audit, Clock clock) {
        this.users = users;
        this.kyc = kyc;
        this.transactions = transactions;
        this.audit = audit;
        this.clock = clock;
    }

    @GetMapping
    @Operation(summary = "My profile")
    public ProfileView me() {
        return ProfileView.from(users.findById(CurrentUser.id()).orElseThrow());
    }

    @PatchMapping
    @Transactional
    @Operation(summary = "Update profile: country + phone (required before KYC), salary day (1-31), expected salary (kobo)")
    public ProfileView update(@Valid @RequestBody UpdateProfileRequest req) {
        User u = users.findById(CurrentUser.id()).orElseThrow();
        if (req.timezone() != null) {
            try {
                ZoneId.of(req.timezone());
            } catch (DateTimeException e) {
                throw ApiException.badRequest("INVALID_TIMEZONE", "Unknown timezone " + req.timezone());
            }
        }
        if (req.country() != null && !req.country().equals(u.getCountry())
                && kyc.findByUserId(u.getId()).map(k -> k.getIdentityVerifiedAt() != null).orElse(false)) {
            throw ApiException.conflict("COUNTRY_LOCKED", "Country cannot change after identity verification has started");
        }
        u.updateProfile(req.firstName(), req.lastName(), req.country(), req.phone(), req.salaryDay(),
                req.expectedSalaryAmount(), req.timezone(), Instant.now(clock));
        kyc.findByUserId(u.getId()).filter(k -> req.country() != null && k.getIdentityVerifiedAt() == null)
                .ifPresent(k -> k.changeCountry(req.country(), Instant.now(clock)));
        audit.record(u.getId(), "PROFILE_UPDATED", "USER", u.getId(), null);
        return ProfileView.from(u);
    }

    @GetMapping("/export")
    @Transactional  // read-write: it writes an audit entry
    @Operation(summary = "Download all my data (privacy: data portability)")
    public DataExport export() {
        Long id = CurrentUser.id();
        DataExport out = new DataExport(Instant.now(clock), ProfileView.from(users.findById(id).orElseThrow()),
                kyc.findByUserId(id).map(k -> k.getStatus().name()).orElse("NOT_STARTED"),
                transactions.findByUserIdOrderByCreatedAtAsc(id).stream()
                        .map(com.paysplit.transaction.TransactionView::from).toList());
        audit.record(id, "DATA_EXPORTED", "USER", id, null);
        return out;
    }

    public record DataExport(Instant exportedAt, ProfileView profile, String kycStatus,
                             java.util.List<com.paysplit.transaction.TransactionView> transactions) {}
}
