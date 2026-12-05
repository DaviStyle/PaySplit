package com.paysplit.ledger;

import jakarta.persistence.*;

@Entity
@Table(name = "journal_lines")
public class JournalLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journal_entry_id", nullable = false)
    private JournalEntry journalEntry;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LedgerAccountCode accountCode;

    @Column(nullable = false)
    private Long debit;

    @Column(nullable = false)
    private Long credit;

    protected JournalLine() {
    }

    public JournalLine(
            LedgerAccountCode accountCode,
            Long debit,
            Long credit) {

        this.accountCode = accountCode;
        this.debit = debit;
        this.credit = credit;
    }

    void setJournalEntry(JournalEntry journalEntry) {
        this.journalEntry = journalEntry;
    }

    public Long getId() {
        return id;
    }

    public LedgerAccountCode getAccountCode() {
        return accountCode;
    }

    public Long getDebit() {
        return debit;
    }

    public Long getCredit() {
        return credit;
    }
}