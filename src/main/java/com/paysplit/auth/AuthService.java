package com.paysplit.auth;

import com.paysplit.audit.AuditService;
import com.paysplit.auth.AuthDtos.*;
import com.paysplit.common.ApiException;
import com.paysplit.config.PaySplitProperties;
import com.paysplit.notification.NotificationService;
import com.paysplit.notification.NotificationType;
import com.paysplit.security.DataProtector;
import com.paysplit.user.Role;
import com.paysplit.user.User;
import com.paysplit.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

@Service
public class AuthService {

    private static final String GENERIC_SENT = "If the details are valid, we have sent a code to that email address.";

    private final UserRepository users;
    private final OneTimeCodeRepository codes;
    private final RefreshTokenRepository refreshTokens;
    private final TokenService tokens;
    private final PasswordEncoder passwordEncoder;
    private final DataProtector protector;
    private final NotificationService notifications;
    private final AuditService audit;
    private final PaySplitProperties props;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;

    public AuthService(UserRepository users, OneTimeCodeRepository codes, RefreshTokenRepository refreshTokens,
                       TokenService tokens, PasswordEncoder passwordEncoder, DataProtector protector,
                       NotificationService notifications, AuditService audit, PaySplitProperties props, Clock clock) {
        this.users = users;
        this.codes = codes;
        this.refreshTokens = refreshTokens;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.protector = protector;
        this.notifications = notifications;
        this.audit = audit;
        this.props = props;
        this.clock = clock;
        // Used so a login for an unknown email takes as long as one for a known email (no user enumeration by timing).
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Transactional
    public RegisterResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        var existing = users.findByEmailIgnoreCase(email);
        if (existing.isPresent()) {
            // Same response as a new signup, so the endpoint cannot be used to discover who has an account.
            notifications.emailOnly(email, "PaySplit: sign-up attempt",
                    "Someone tried to create a PaySplit account with this email. If it was you, sign in or reset your password instead.");
            return new RegisterResponse(null, email, "Account created. Check your email for a verification code.");
        }
        Instant now = Instant.now(clock);
        User user = users.save(new User(email, passwordEncoder.encode(req.password()), req.firstName().trim(),
                req.lastName().trim(), Role.USER, props.defaultTimezone(), props.defaultCurrency(), now));
        sendCode(user, CodePurpose.EMAIL_VERIFICATION);
        audit.record(user.getId(), "USER_REGISTERED", "USER", user.getId(), null);
        return new RegisterResponse(user.getId(), email, "Account created. Check your email for a verification code.");
    }

    @Transactional
    public MessageResponse verifyEmail(VerifyEmailRequest req) {
        User user = users.findByEmailIgnoreCase(normalize(req.email()))
                .orElseThrow(AuthService::invalidCode);
        if (user.isEmailVerified()) {
            return new MessageResponse("Email already verified.");
        }
        consumeCode(user, CodePurpose.EMAIL_VERIFICATION, req.code());
        user.markEmailVerified(Instant.now(clock));
        audit.record(user.getId(), "EMAIL_VERIFIED", "USER", user.getId(), null);
        notifications.notify(user.getId(), NotificationType.WELCOME, "Welcome to PaySplit",
                "Your email is verified. Next: complete your profile and identity verification to unlock salary splitting.", true);
        return new MessageResponse("Email verified. You can now sign in.");
    }

    @Transactional
    public MessageResponse resendVerification(EmailRequest req) {
        users.findByEmailIgnoreCase(normalize(req.email()))
                .filter(u -> !u.isEmailVerified())
                .ifPresent(u -> sendCode(u, CodePurpose.EMAIL_VERIFICATION));
        return new MessageResponse(GENERIC_SENT);
    }

    @Transactional
    public TokenResponse login(LoginRequest req) {
        var user = users.findByEmailIgnoreCase(normalize(req.email()));
        boolean ok = passwordEncoder.matches(req.password(), user.map(User::getPasswordHash).orElse(dummyHash));
        if (user.isEmpty() || !ok) {
            audit.recordIndependently(user.map(User::getId).orElse(null), "LOGIN_FAILED", "USER",
                    user.map(User::getId).orElse(null), null);
            throw new BadCredentialsException("bad credentials");
        }
        User u = user.get();
        if (!u.isEmailVerified()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED",
                    "Verify your email before signing in. We can resend the code.");
        }
        audit.record(u.getId(), "LOGIN_SUCCEEDED", "USER", u.getId(), null);
        notifications.notify(u.getId(), NotificationType.NEW_LOGIN, "New sign-in",
                "Your PaySplit account was just signed in to. If this wasn't you, reset your password now.", true);
        return tokens.issue(u);
    }

    @Transactional
    public TokenResponse refresh(RefreshRequest req) {
        Instant now = Instant.now(clock);
        RefreshToken token = refreshTokens.findByTokenHash(tokens.hash(req.refreshToken()))
                .filter(t -> t.isActive(now))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN",
                        "Session expired. Please sign in again."));
        token.revoke(now); // rotation: each refresh token works exactly once
        User user = users.findById(token.getUserId()).orElseThrow();
        return tokens.issue(user);
    }

    @Transactional
    public void logout(RefreshRequest req) {
        refreshTokens.findByTokenHash(tokens.hash(req.refreshToken()))
                .ifPresent(t -> t.revoke(Instant.now(clock)));
    }

    @Transactional
    public MessageResponse forgotPassword(EmailRequest req) {
        users.findByEmailIgnoreCase(normalize(req.email()))
                .ifPresent(u -> sendCode(u, CodePurpose.PASSWORD_RESET));
        return new MessageResponse(GENERIC_SENT);
    }

    @Transactional
    public MessageResponse resetPassword(ResetPasswordRequest req) {
        User user = users.findByEmailIgnoreCase(normalize(req.email()))
                .orElseThrow(AuthService::invalidCode);
        consumeCode(user, CodePurpose.PASSWORD_RESET, req.code());
        Instant now = Instant.now(clock);
        user.changePassword(passwordEncoder.encode(req.newPassword()), now);
        user.markEmailVerified(now); // receiving the code proves ownership of the inbox
        refreshTokens.revokeAllForUser(user.getId(), now); // sign out every device
        audit.record(user.getId(), "PASSWORD_RESET", "USER", user.getId(), null);
        notifications.notify(user.getId(), NotificationType.PASSWORD_CHANGED, "Password changed",
                "Your PaySplit password was changed and all sessions were signed out.", true);
        return new MessageResponse("Password updated. Please sign in.");
    }

    private void sendCode(User user, CodePurpose purpose) {
        Instant now = Instant.now(clock);
        var latest = codes.findFirstByUserIdAndPurposeAndUsedAtIsNullOrderByCreatedAtDesc(user.getId(), purpose);
        if (latest.isPresent() && latest.get().getCreatedAt().isAfter(now.minus(Duration.ofSeconds(60)))) {
            return; // cooldown: at most one code a minute
        }
        codes.findByUserIdAndPurposeAndUsedAtIsNull(user.getId(), purpose).forEach(c -> c.invalidate(now));
        String code = String.format("%06d", random.nextInt(1_000_000));
        codes.save(new OneTimeCode(user.getId(), purpose, protector.hmac(purpose + ":" + code),
                now.plus(props.auth().codeTtl()), now));
        String what = purpose == CodePurpose.EMAIL_VERIFICATION ? "verify your email" : "reset your password";
        notifications.emailOnly(user.getEmail(), "PaySplit code: " + code,
                "Hi " + user.getFirstName() + ",\n\nUse this code to " + what + ": " + code
                        + "\nIt expires in " + props.auth().codeTtl().toMinutes() + " minutes. If you didn't ask for it, ignore this email.");
    }

    private void consumeCode(User user, CodePurpose purpose, String code) {
        Instant now = Instant.now(clock);
        OneTimeCode otc = codes.findFirstByUserIdAndPurposeAndUsedAtIsNullOrderByCreatedAtDesc(user.getId(), purpose)
                .filter(c -> c.isUsable(now))
                .orElseThrow(AuthService::invalidCode);
        otc.recordAttempt();
        if (!java.security.MessageDigest.isEqual(otc.getCodeHash().getBytes(),
                protector.hmac(purpose + ":" + code).getBytes())) {
            codes.saveAndFlush(otc);
            throw invalidCode();
        }
        otc.markUsed(now);
    }

    private static ApiException invalidCode() {
        return ApiException.badRequest("INVALID_CODE", "The code is invalid or has expired");
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
