package com.paysplit.auth;

import com.paysplit.auth.AuthDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@SecurityRequirements // public endpoints
@Tag(name = "Auth", description = "Sign up, email verification, sign in, token refresh, password reset. Rate limited per IP.")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an account; a 6-digit verification code is emailed")
    public RegisterResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Verify email with the emailed code")
    public MessageResponse verifyEmail(@Valid @RequestBody VerifyEmailRequest req) {
        return auth.verifyEmail(req);
    }

    @PostMapping("/resend-verification")
    @Operation(summary = "Send a new verification code (max one per minute)")
    public MessageResponse resend(@Valid @RequestBody EmailRequest req) {
        return auth.resendVerification(req);
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in; returns a 15-minute access token and a refresh token")
    public TokenResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Exchange a refresh token for new tokens (refresh tokens are single-use)")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest req) {
        return auth.refresh(req);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoke a refresh token")
    public void logout(@Valid @RequestBody RefreshRequest req) {
        auth.logout(req);
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Email a password reset code")
    public MessageResponse forgot(@Valid @RequestBody EmailRequest req) {
        return auth.forgotPassword(req);
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Set a new password with the emailed code; signs out all sessions")
    public MessageResponse reset(@Valid @RequestBody ResetPasswordRequest req) {
        return auth.resetPassword(req);
    }
}
