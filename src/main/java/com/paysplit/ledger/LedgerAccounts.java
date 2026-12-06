package com.paysplit.ledger;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;

import java.time.Clock;
import java.time.Instant;

/** Finds or creates the ledger accounts the rest of the app posts to. */
@Service
public class LedgerAccounts {

    private final LedgerAccountRepository repository;
    private final TransactionTemplate newTx;
    private final Clock clock;

    public LedgerAccounts(LedgerAccountRepository repository, PlatformTransactionManager txManager, Clock clock) {
        this.repository = repository;
        this.newTx = new TransactionTemplate(txManager);
        this.newTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.clock = clock;
    }

    public LedgerAccount providerCash(String currency) {
        return getOrCreate("SYSTEM:PROVIDER_CASH:" + currency, LedgerAccountType.PROVIDER_CASH, null, null, currency);
    }

    public LedgerAccount payoutsInTransit(String currency) {
        return getOrCreate("SYSTEM:PAYOUTS_IN_TRANSIT:" + currency, LedgerAccountType.PAYOUTS_IN_TRANSIT, null, null, currency);
    }

    public LedgerAccount userSalary(Long userId, String currency) {
        return getOrCreate("USER:" + userId + ":SALARY:" + currency, LedgerAccountType.USER_SALARY, userId, null, currency);
    }

    public LedgerAccount wallet(Long userId, Long walletId, String currency) {
        return getOrCreate("WALLET:" + walletId, LedgerAccountType.USER_WALLET, userId, walletId, currency);
    }

    /**
     * Accounts are created in their own short transaction, so two concurrent first-time callers cannot
     * roll back each other's business transaction on the unique code.
     */
    @Transactional(propagation = Propagation.SUPPORTS)
    public LedgerAccount getOrCreate(String code, LedgerAccountType type, Long userId, Long walletId, String currency) {
        return repository.findByCode(code).orElseGet(() -> {
            try {
                newTx.executeWithoutResult(s -> repository.saveAndFlush(
                        new LedgerAccount(code, type, userId, walletId, currency, Instant.now(clock))));
            } catch (DataIntegrityViolationException raced) {
                // another request created it first; fall through and read it
            }
            return repository.findByCode(code).orElseThrow();
        });
    }
}
