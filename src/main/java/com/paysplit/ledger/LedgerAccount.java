package com.paysplit.ledger;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "ledger_accounts")
public class LedgerAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Human-readable unique code, e.g. USER:12:SALARY:NGN, WALLET:5, SYSTEM:PROVIDER_CASH:NGN. */
    @Column(nullable = false, unique = true)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LedgerAccountType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NormalSide normalSide;

    private Long userId;

    private Long walletId;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private Instant createdAt;

    protected LedgerAccount() {
    }

    public LedgerAccount(String code, LedgerAccountType type, Long userId, Long walletId, String currency, Instant now) {
        this.code = code;
        this.type = type;
        this.normalSide = type.normalSide();
        this.userId = userId;
        this.walletId = walletId;
        this.currency = currency;
        this.createdAt = now;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public LedgerAccountType getType() { return type; }
    public NormalSide getNormalSide() { return normalSide; }
    public Long getUserId() { return userId; }
    public Long getWalletId() { return walletId; }
    public String getCurrency() { return currency; }
}
