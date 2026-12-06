package com.paysplit.ledger;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * One balanced money movement. Immutable: corrections are posted as new reversing entries.
 * The unique {@code reference} is the idempotency key: posting the same movement twice is impossible.
 */
@Entity
@Immutable
@Table(name = "journal_entries")
public class JournalEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String reference;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false, length = 3)
    private String currency;

    /** SHA-256 of the canonical lines; lets us tell a harmless replay from a conflicting reuse of a reference. */
    @Column(nullable = false)
    private String payloadHash;

    private Long userId;

    @Column(nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "journalEntry", cascade = CascadeType.PERSIST, fetch = FetchType.LAZY)
    private List<JournalLine> lines = new ArrayList<>();

    protected JournalEntry() {
    }

    public JournalEntry(String reference, String description, String currency, String payloadHash, Long userId,
                        Instant createdAt) {
        this.reference = reference;
        this.description = description;
        this.currency = currency;
        this.payloadHash = payloadHash;
        this.userId = userId;
        this.createdAt = createdAt;
    }

    void addLine(JournalLine line) {
        lines.add(line);
        line.setJournalEntry(this);
    }

    public Long getId() { return id; }
    public String getReference() { return reference; }
    public String getDescription() { return description; }
    public String getCurrency() { return currency; }
    public String getPayloadHash() { return payloadHash; }
    public Long getUserId() { return userId; }
    public Instant getCreatedAt() { return createdAt; }
    public List<JournalLine> getLines() { return lines; }
}
