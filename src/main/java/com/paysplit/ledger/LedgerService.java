package com.paysplit.ledger;

import com.paysplit.common.ApiException;
import com.paysplit.common.Hashing;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The only way money moves in PaySplit. Every call writes one balanced journal entry (debits == credits).
 * Balances are always derived by summing lines; nothing stores or edits a balance in place.
 */
@Service
public class LedgerService {

    private final JournalEntryRepository entries;
    private final JournalLineRepository lines;
    private final LedgerAccountRepository accounts;
    private final Clock clock;

    public LedgerService(JournalEntryRepository entries, JournalLineRepository lines, LedgerAccountRepository accounts,
                         Clock clock) {
        this.entries = entries;
        this.lines = lines;
        this.accounts = accounts;
        this.clock = clock;
    }

    /**
     * Posts a journal entry. Must run inside the caller's transaction so the money movement commits or rolls back
     * together with the business record (payout, split run, ...).
     *
     * <p>Idempotent by {@code reference}: replaying the identical movement returns the existing entry; reusing the
     * reference for a different movement is rejected with 409.
     *
     * <p>Accounts that must not go negative (user salary and wallets) are locked with SELECT ... FOR UPDATE in a
     * fixed order (by id) to avoid deadlocks, then checked for sufficient balance.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public JournalEntry post(String reference, String description, String currency, Long userId, List<Posting> postings) {
        validate(currency, postings);
        String hash = payloadHash(currency, postings);

        var existing = entries.findByReference(reference);
        if (existing.isPresent()) {
            if (!existing.get().getPayloadHash().equals(hash)) {
                throw ApiException.conflict("LEDGER_REFERENCE_CONFLICT",
                        "Reference " + reference + " was already used for a different movement");
            }
            return existing.get();
        }

        // Lock every account that is debited and must stay non-negative, in id order.
        postings.stream()
                .filter(p -> mustStayNonNegative(p.account()) && p.side() != p.account().getNormalSide())
                .map(p -> p.account().getId())
                .distinct()
                .sorted()
                .forEach(id -> accounts.lockById(id).orElseThrow());

        for (LedgerAccount account : postings.stream().map(Posting::account).distinct().toList()) {
            if (!mustStayNonNegative(account)) continue;
            long change = postings.stream().filter(p -> p.account().getId().equals(account.getId()))
                    .mapToLong(p -> p.side() == account.getNormalSide() ? p.amount() : -p.amount()).sum();
            if (change < 0 && balance(account) + change < 0) {
                throw ApiException.unprocessable("INSUFFICIENT_FUNDS", "Insufficient balance in " + describe(account));
            }
        }

        JournalEntry entry = new JournalEntry(reference, description, currency, hash, userId, Instant.now(clock));
        for (Posting p : postings) {
            entry.addLine(p.side() == NormalSide.DEBIT
                    ? new JournalLine(p.account(), p.amount(), 0)
                    : new JournalLine(p.account(), 0, p.amount()));
        }
        return entries.saveAndFlush(entry);
    }

    /** Balance in minor units, positive on the account's normal side. */
    @Transactional(readOnly = true)
    public long balance(LedgerAccount account) {
        long debits = lines.totalDebits(account.getId());
        long credits = lines.totalCredits(account.getId());
        return account.getNormalSide() == NormalSide.DEBIT ? debits - credits : credits - debits;
    }

    private static void validate(String currency, List<Posting> postings) {
        if (postings == null || postings.size() < 2) {
            throw new IllegalArgumentException("A journal entry needs at least two lines");
        }
        long debits = 0;
        long credits = 0;
        for (Posting p : postings) {
            if (p.amount() <= 0) throw new IllegalArgumentException("Line amounts must be positive");
            if (!p.account().getCurrency().equals(currency)) {
                throw new IllegalArgumentException("Currency mismatch on account " + p.account().getCode());
            }
            if (p.side() == NormalSide.DEBIT) debits = Math.addExact(debits, p.amount());
            else credits = Math.addExact(credits, p.amount());
        }
        if (debits != credits) {
            throw new IllegalStateException("Unbalanced journal: debits " + debits + " != credits " + credits);
        }
    }

    private static String payloadHash(String currency, List<Posting> postings) {
        String canonical = postings.stream()
                .sorted(Comparator.comparing((Posting p) -> p.account().getCode()).thenComparing(Posting::side)
                        .thenComparingLong(Posting::amount))
                .map(p -> p.account().getCode() + "|" + p.side() + "|" + p.amount())
                .collect(Collectors.joining(";"));
        return Hashing.sha256Hex(currency + ";" + canonical);
    }

    private static boolean mustStayNonNegative(LedgerAccount a) {
        return a.getType() == LedgerAccountType.USER_SALARY || a.getType() == LedgerAccountType.USER_WALLET
                || a.getType() == LedgerAccountType.PAYOUTS_IN_TRANSIT;
    }

    private static String describe(LedgerAccount a) {
        return switch (a.getType()) {
            case USER_SALARY -> "salary account";
            case USER_WALLET -> "wallet";
            default -> a.getCode();
        };
    }
}
