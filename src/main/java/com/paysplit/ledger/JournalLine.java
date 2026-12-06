package com.paysplit.ledger;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "journal_lines")
public class JournalLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journal_entry_id", nullable = false)
    private JournalEntry journalEntry;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ledger_account_id", nullable = false)
    private LedgerAccount ledgerAccount;

    @Column(nullable = false)
    private long debit;

    @Column(nullable = false)
    private long credit;

    protected JournalLine() {
    }

    JournalLine(LedgerAccount ledgerAccount, long debit, long credit) {
        this.ledgerAccount = ledgerAccount;
        this.debit = debit;
        this.credit = credit;
    }

    void setJournalEntry(JournalEntry journalEntry) {
        this.journalEntry = journalEntry;
    }

    public Long getId() { return id; }
    public LedgerAccount getLedgerAccount() { return ledgerAccount; }
    public long getDebit() { return debit; }
    public long getCredit() { return credit; }
}
