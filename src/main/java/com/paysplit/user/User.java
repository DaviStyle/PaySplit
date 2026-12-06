package com.paysplit.user;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String firstName;

    @Column(nullable = false)
    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    private Instant emailVerifiedAt;

    /** ISO 3166-1 alpha-2, e.g. NG. Drives which KYC adapter is used. */
    private String country;

    private String phone;

    /** Day of month (1-31) the salary normally arrives. */
    private Integer salaryDay;

    /** Optional expected salary in minor units, used to validate fixed rules up front. */
    private Long expectedSalaryAmount;

    @Column(nullable = false)
    private String timezone;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected User() {
    }

    public User(String email, String passwordHash, String firstName, String lastName, Role role,
                String timezone, String currency, Instant now) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.firstName = firstName;
        this.lastName = lastName;
        this.role = role;
        this.timezone = timezone;
        this.currency = currency;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void markEmailVerified(Instant now) {
        if (emailVerifiedAt == null) {
            emailVerifiedAt = now;
            updatedAt = now;
        }
    }

    public void changePassword(String newHash, Instant now) {
        this.passwordHash = newHash;
        this.updatedAt = now;
    }

    public void updateProfile(String firstName, String lastName, String country, String phone, Integer salaryDay,
                              Long expectedSalaryAmount, String timezone, Instant now) {
        if (firstName != null) this.firstName = firstName;
        if (lastName != null) this.lastName = lastName;
        if (country != null) this.country = country;
        if (phone != null) this.phone = phone;
        if (salaryDay != null) this.salaryDay = salaryDay;
        if (expectedSalaryAmount != null) this.expectedSalaryAmount = expectedSalaryAmount;
        if (timezone != null) this.timezone = timezone;
        this.updatedAt = now;
    }

    public boolean isEmailVerified() { return emailVerifiedAt != null; }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getFullName() { return firstName + " " + lastName; }
    public Role getRole() { return role; }
    public Instant getEmailVerifiedAt() { return emailVerifiedAt; }
    public String getCountry() { return country; }
    public String getPhone() { return phone; }
    public Integer getSalaryDay() { return salaryDay; }
    public Long getExpectedSalaryAmount() { return expectedSalaryAmount; }
    public String getTimezone() { return timezone; }
    public String getCurrency() { return currency; }
    public Instant getCreatedAt() { return createdAt; }
}
