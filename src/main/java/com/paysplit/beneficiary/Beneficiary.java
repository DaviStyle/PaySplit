package com.paysplit.beneficiary;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * A person or business the user pays. The account number is stored AES-GCM encrypted;
 * only the last 4 digits are kept in clear text for display.
 */
@Entity
@Table(name = "beneficiaries")
public class Beneficiary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false)
    private String name;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BeneficiaryCategory category;
    @Column(nullable = false)
    private String bankName;
    @Column(nullable = false)
    private String bankCode;
    @Column(name = "account_number_enc", nullable = false)
    private String accountNumberEncrypted;
    @Column(nullable = false, length = 4)
    private String accountLast4;
    private String accountName;
    @Column(nullable = false, length = 3)
    private String currency;
    private String recipientCode;
    @Column(nullable = false)
    private boolean active = true;
    @Column(nullable = false)
    private Instant createdAt;
    @Column(nullable = false)
    private Instant updatedAt;

    protected Beneficiary() {
    }

    public Beneficiary(Long userId, String name, BeneficiaryCategory category, String bankName, String bankCode,
                       String accountNumberEncrypted, String accountLast4, String accountName, String currency,
                       String recipientCode, Instant now) {
        this.userId = userId;
        this.name = name;
        this.category = category;
        this.bankName = bankName;
        this.bankCode = bankCode;
        this.accountNumberEncrypted = accountNumberEncrypted;
        this.accountLast4 = accountLast4;
        this.accountName = accountName;
        this.currency = currency;
        this.recipientCode = recipientCode;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void update(String name, BeneficiaryCategory category, Instant now) {
        if (name != null) this.name = name;
        if (category != null) this.category = category;
        this.updatedAt = now;
    }

    public void deactivate(Instant now) {
        this.active = false;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getName() { return name; }
    public BeneficiaryCategory getCategory() { return category; }
    public String getBankName() { return bankName; }
    public String getBankCode() { return bankCode; }
    public String getAccountNumberEncrypted() { return accountNumberEncrypted; }
    public String getAccountLast4() { return accountLast4; }
    public String getAccountName() { return accountName; }
    public String getCurrency() { return currency; }
    public String getRecipientCode() { return recipientCode; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
}
