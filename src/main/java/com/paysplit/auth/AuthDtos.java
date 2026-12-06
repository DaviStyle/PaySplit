package com.paysplit.auth;

import jakarta.validation.constraints.*;

/** Request and response bodies for /api/v1/auth. */
public final class AuthDtos {

    private AuthDtos() {
    }

    static final String PASSWORD_RULE = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,72}$";
    static final String PASSWORD_MESSAGE =
            "Password must be 8-72 characters with an uppercase letter, a lowercase letter, a digit and a symbol";

    public record RegisterRequest(
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(regexp = PASSWORD_RULE, message = PASSWORD_MESSAGE) String password,
            @NotBlank String confirmPassword) {

        @com.fasterxml.jackson.annotation.JsonIgnore // validation helper, not a JSON field
        @AssertTrue(message = "Passwords do not match")
        public boolean isPasswordConfirmed() {
            return password != null && password.equals(confirmPassword);
        }
    }

    public record RegisterResponse(Long userId, String email, String message) {}

    public record VerifyEmailRequest(@NotBlank @Email String email,
                                     @NotBlank @Pattern(regexp = "\\d{6}", message = "Code must be 6 digits") String code) {}

    public record EmailRequest(@NotBlank @Email String email) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    public record RefreshRequest(@NotBlank String refreshToken) {}

    public record ResetPasswordRequest(
            @NotBlank @Email String email,
            @NotBlank @Pattern(regexp = "\\d{6}", message = "Code must be 6 digits") String code,
            @NotBlank @Pattern(regexp = PASSWORD_RULE, message = PASSWORD_MESSAGE) String newPassword) {}

    public record TokenResponse(String tokenType, String accessToken, long expiresIn, String refreshToken,
                                boolean emailVerified) {}

    public record MessageResponse(String message) {}
}
