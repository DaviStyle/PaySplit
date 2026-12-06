package com.paysplit.user;

import jakarta.validation.constraints.*;

import java.time.Instant;

public final class ProfileDtos {

    private ProfileDtos() {
    }

    public record UpdateProfileRequest(
            @Size(min = 1, max = 100) String firstName,
            @Size(min = 1, max = 100) String lastName,
            @Pattern(regexp = "^[A-Z]{2}$", message = "Country must be an ISO code like NG") String country,
            @Pattern(regexp = "^\\+?\\d{10,15}$", message = "Phone must be 10-15 digits, optionally starting with +") String phone,
            @Min(1) @Max(31) Integer salaryDay,
            @Positive @Max(100_000_000_000L) Long expectedSalaryAmount,
            @Size(max = 50) String timezone) {

        @com.fasterxml.jackson.annotation.JsonIgnore // validation helper, not a JSON field
        @AssertTrue(message = "Nigerian numbers look like 08012345678 or +2348012345678")
        public boolean isPhoneValidForCountry() {
            if (phone == null || !"NG".equals(country)) return true;
            return phone.matches("^(\\+234|0)[789][01]\\d{8}$");
        }
    }

    public record ProfileView(Long id, String email, String firstName, String lastName, String role, boolean emailVerified,
                              String country, String phone, Integer salaryDay, Long expectedSalaryAmount,
                              String timezone, String currency, Instant createdAt, boolean profileComplete) {

        public static ProfileView from(User u) {
            return new ProfileView(u.getId(), u.getEmail(), u.getFirstName(), u.getLastName(), u.getRole().name(),
                    u.isEmailVerified(), u.getCountry(), u.getPhone(), u.getSalaryDay(), u.getExpectedSalaryAmount(),
                    u.getTimezone(), u.getCurrency(), u.getCreatedAt(), u.getCountry() != null && u.getPhone() != null);
        }
    }
}
