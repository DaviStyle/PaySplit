package com.paysplit.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface JournalLineRepository extends JpaRepository<JournalLine, Long> {

    @Query("select coalesce(sum(l.debit), 0) from JournalLine l where l.ledgerAccount.id = :accountId")
    long totalDebits(Long accountId);

    @Query("select coalesce(sum(l.credit), 0) from JournalLine l where l.ledgerAccount.id = :accountId")
    long totalCredits(Long accountId);

    /** Per-currency trial balance: [currency, total debits, total credits]. Debits must equal credits. */
    @Query("select a.currency, coalesce(sum(l.debit),0), coalesce(sum(l.credit),0) from JournalLine l join l.ledgerAccount a group by a.currency")
    List<Object[]> trialBalance();

    /** [account type, debits, credits] across all accounts. */
    @Query("select a.type, coalesce(sum(l.debit),0), coalesce(sum(l.credit),0) from JournalLine l join l.ledgerAccount a group by a.type")
    List<Object[]> totalsByType();
}
