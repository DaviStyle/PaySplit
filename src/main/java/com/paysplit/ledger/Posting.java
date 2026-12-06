package com.paysplit.ledger;

/** One requested line: move {@code amount} on the given side of an account. */
public record Posting(LedgerAccount account, NormalSide side, long amount) {

    public static Posting debit(LedgerAccount account, long amount) {
        return new Posting(account, NormalSide.DEBIT, amount);
    }

    public static Posting credit(LedgerAccount account, long amount) {
        return new Posting(account, NormalSide.CREDIT, amount);
    }
}
