package com.paysplit.wallet;

import com.paysplit.audit.AuditService;
import com.paysplit.common.ApiException;
import com.paysplit.kyc.EligibilityService;
import com.paysplit.ledger.LedgerAccounts;
import com.paysplit.ledger.LedgerService;
import com.paysplit.ledger.Posting;
import com.paysplit.splitrule.SplitRuleRepository;
import com.paysplit.transaction.Direction;
import com.paysplit.transaction.TransactionRecorder;
import com.paysplit.transaction.TransactionStatus;
import com.paysplit.transaction.TransactionType;
import com.paysplit.user.User;
import com.paysplit.user.UserRepository;
import com.paysplit.wallet.WalletDtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class WalletService {

    private final WalletRepository wallets;
    private final UserRepository users;
    private final SplitRuleRepository rules;
    private final LedgerAccounts accounts;
    private final LedgerService ledger;
    private final EligibilityService eligibility;
    private final TransactionRecorder recorder;
    private final AuditService audit;
    private final Clock clock;

    public WalletService(WalletRepository wallets, UserRepository users, SplitRuleRepository rules,
                         LedgerAccounts accounts, LedgerService ledger, EligibilityService eligibility,
                         TransactionRecorder recorder, AuditService audit, Clock clock) {
        this.wallets = wallets;
        this.users = users;
        this.rules = rules;
        this.accounts = accounts;
        this.ledger = ledger;
        this.eligibility = eligibility;
        this.recorder = recorder;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public WalletView create(Long userId, CreateWalletRequest req) {
        User user = users.findById(userId).orElseThrow();
        Wallet w = wallets.save(new Wallet(userId, req.name().trim(), req.category(), user.getCurrency(),
                req.targetAmount(), Instant.now(clock)));
        accounts.wallet(userId, w.getId(), w.getCurrency());
        audit.record(userId, "WALLET_CREATED", "WALLET", w.getId(), null);
        return view(w);
    }

    @Transactional(readOnly = true)
    public List<WalletView> list(Long userId) {
        return wallets.findByUserIdAndActiveTrueOrderByCreatedAtAsc(userId).stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public WalletView get(Long userId, Long walletId) {
        return view(owned(userId, walletId));
    }

    @Transactional
    public WalletView update(Long userId, Long walletId, UpdateWalletRequest req) {
        Wallet w = owned(userId, walletId);
        w.update(req.name() == null ? null : req.name().trim(), req.category(), req.targetAmount(),
                Boolean.TRUE.equals(req.clearTarget()), Instant.now(clock));
        audit.record(userId, "WALLET_UPDATED", "WALLET", w.getId(), null);
        return view(w);
    }

    /** A wallet can be closed only when empty and no rule points at it, so money can never be stranded. */
    @Transactional
    public void delete(Long userId, Long walletId) {
        Wallet w = owned(userId, walletId);
        if (balance(w) != 0) {
            throw ApiException.conflict("WALLET_NOT_EMPTY", "Move the balance back to your salary account before deleting");
        }
        if (rules.findByWalletId(w.getId()).isPresent()) {
            throw ApiException.conflict("WALLET_HAS_RULE", "Delete this wallet's split rule first");
        }
        w.deactivate(Instant.now(clock));
        audit.record(userId, "WALLET_DELETED", "WALLET", w.getId(), null);
    }

    /**
     * Moves money from a wallet back to the salary account. Safe to retry: the client's Idempotency-Key
     * becomes the ledger reference, so a repeated request cannot move the money twice.
     */
    @Transactional
    public WalletView withdrawToSalary(Long userId, Long walletId, long amount, String idempotencyKey) {
        eligibility.requireVerified(userId);
        if (idempotencyKey == null || !idempotencyKey.matches("[A-Za-z0-9_-]{8,64}")) {
            throw ApiException.badRequest("IDEMPOTENCY_KEY_REQUIRED", "Send an Idempotency-Key header (8-64 letters, digits, - or _)");
        }
        Wallet w = owned(userId, walletId);
        String reference = "WDR-" + userId + "-" + idempotencyKey;
        var walletAccount = accounts.wallet(userId, w.getId(), w.getCurrency());
        var salary = accounts.userSalary(userId, w.getCurrency());
        ledger.post(reference, "Wallet to salary account", w.getCurrency(), userId,
                List.of(Posting.debit(walletAccount, amount), Posting.credit(salary, amount)));
        recorder.record(userId, TransactionType.WALLET_WITHDRAWAL, Direction.INTERNAL, amount, w.getCurrency(),
                TransactionStatus.SUCCESS, reference, "Moved from " + w.getName() + " to salary account", w.getName(),
                w.getId(), null, null, null);
        audit.record(userId, "WALLET_WITHDRAWAL", "WALLET", w.getId(), "amount=" + amount);
        return view(w);
    }

    public long balance(Wallet w) {
        return ledger.balance(accounts.wallet(w.getUserId(), w.getId(), w.getCurrency()));
    }

    private Wallet owned(Long userId, Long walletId) {
        return wallets.findByIdAndUserIdAndActiveTrue(walletId, userId).orElseThrow(() -> ApiException.notFound("Wallet"));
    }

    private WalletView view(Wallet w) {
        long balance = balance(w);
        Integer progress = w.getTargetAmount() == null ? null
                : (int) Math.min(10_000L, java.math.BigInteger.valueOf(balance).multiply(java.math.BigInteger.valueOf(10_000))
                        .divide(java.math.BigInteger.valueOf(w.getTargetAmount())).longValue());
        Long ruleId = rules.findByWalletId(w.getId()).map(r -> r.getId()).orElse(null);
        return new WalletView(w.getId(), w.getName(), w.getCategory(), w.getCurrency(), balance, w.getTargetAmount(),
                progress, ruleId, w.getCreatedAt());
    }
}
