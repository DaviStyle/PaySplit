package com.paysplit.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JournalLineRepository
        extends JpaRepository<JournalLine, Long> {

    @Query("""
                SELECT COALESCE(SUM(line.debit), 0)
                FROM JournalLine line
                WHERE line.accountCode = :account
            """)
    Long getTotalDebits(@Param("account") LedgerAccountCode account);

    @Query("""
                SELECT COALESCE(SUM(line.credit), 0)
                FROM JournalLine line
                WHERE line.accountCode = :account
            """)
    Long getTotalCredits(@Param("account") LedgerAccountCode account);
}
