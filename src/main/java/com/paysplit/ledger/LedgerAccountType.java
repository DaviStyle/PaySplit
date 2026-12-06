package com.paysplit.ledger;

/**
 * Chart of accounts.
 * <ul>
 *   <li>PROVIDER_CASH (asset, debit-normal): money actually held at the payment provider for all users.</li>
 *   <li>USER_SALARY (liability, credit-normal): what PaySplit owes a user in their salary collection account.</li>
 *   <li>USER_WALLET (liability, credit-normal): a user's savings wallet.</li>
 *   <li>PAYOUTS_IN_TRANSIT (liability, credit-normal): money reserved for a transfer the provider has not confirmed yet.</li>
 * </ul>
 * Invariant: PROVIDER_CASH = sum(USER_SALARY) + sum(USER_WALLET) + PAYOUTS_IN_TRANSIT.
 */
public enum LedgerAccountType {
    PROVIDER_CASH(NormalSide.DEBIT),
    USER_SALARY(NormalSide.CREDIT),
    USER_WALLET(NormalSide.CREDIT),
    PAYOUTS_IN_TRANSIT(NormalSide.CREDIT);

    private final NormalSide normalSide;

    LedgerAccountType(NormalSide normalSide) {
        this.normalSide = normalSide;
    }

    public NormalSide normalSide() {
        return normalSide;
    }
}
