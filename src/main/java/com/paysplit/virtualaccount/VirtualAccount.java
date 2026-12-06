package com.paysplit.virtualaccount;

import jakarta.persistence.*;

import java.time.Instant;

/** The user's dedicated salary collection account at the payment provider (a Paystack dedicated NUBAN). */
@Entity
@Table(name = "virtual_accounts")
public class VirtualAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private Long userId;
    @Column(nullable = false)
    private String provider;
    @Column(unique = true)
    private String customerCode;
    @Column(unique = true)
    private String accountNumber;
    private String accountName;
    private String bankName;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VirtualAccountStatus status;
    private String failureReason;
    @Column(nullable = false)
    private Instant createdAt;
    @Column(nullable = false)
    private Instant updatedAt;

    protected VirtualAccount() {
    }

    public VirtualAccount(Long userId, String provider, Instant now) {
        this.userId = userId;
        this.provider = provider;
        this.status = VirtualAccountStatus.PENDING;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void activate(String customerCode, String accountNumber, String accountName, String bankName, Instant now) {
        if (customerCode != null) this.customerCode = customerCode;
        this.accountNumber = accountNumber;
        this.accountName = accountName;
        this.bankName = bankName;
        this.status = VirtualAccountStatus.ACTIVE;
        this.failureReason = null;
        this.updatedAt = now;
    }

    public void pending(String customerCode, String reason, Instant now) {
        if (customerCode != null) this.customerCode = customerCode;
        this.status = VirtualAccountStatus.PENDING;
        this.failureReason = reason;
        this.updatedAt = now;
    }

    public void fail(String reason, Instant now) {
        this.status = VirtualAccountStatus.FAILED;
        this.failureReason = reason;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getProvider() { return provider; }
    public String getCustomerCode() { return customerCode; }
    public String getAccountNumber() { return accountNumber; }
    public String getAccountName() { return accountName; }
    public String getBankName() { return bankName; }
    public VirtualAccountStatus getStatus() { return status; }
    public String getFailureReason() { return failureReason; }
}
