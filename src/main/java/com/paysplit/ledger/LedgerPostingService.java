package com.paysplit.ledger;

import com.paysplit.ledger.dto.JournalRequest;
import com.paysplit.ledger.dto.JournalResponse;
import com.paysplit.ledger.dto.JournalLineRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class LedgerPostingService {

    private final JournalEntryRepository journalEntryRepository;
    private final JournalLineRepository journalLineRepository;

    public LedgerPostingService(
            JournalEntryRepository journalEntryRepository,
            JournalLineRepository journalLineRepository) {

        this.journalEntryRepository = journalEntryRepository;
        this.journalLineRepository = journalLineRepository;
    }

    @Transactional
    public JournalResponse post(JournalRequest request) {

        var existing = journalEntryRepository.findByReference(
                request.reference());

        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        if (request.lines().size() < 2) {
            throw new IllegalArgumentException(
                    "A journal must contain at least two lines");
        }

        long totalDebits = 0;
        long totalCredits = 0;

        for (JournalLineRequest line : request.lines()) {

            if (line.debit() < 0 || line.credit() < 0) {
                throw new IllegalArgumentException(
                        "Debit and credit cannot be negative");
            }

            boolean hasDebit = line.debit() > 0;
            boolean hasCredit = line.credit() > 0;

            if (hasDebit == hasCredit) {
                throw new IllegalArgumentException(
                        "Each line must contain either a debit or credit, not both");
            }

            totalDebits = Math.addExact(totalDebits, line.debit());
            totalCredits = Math.addExact(totalCredits, line.credit());
        }

        if (totalDebits == 0 || totalCredits == 0) {
            throw new IllegalArgumentException(
                    "Journal must contain debit and credit amounts");
        }

        if (totalDebits != totalCredits) {
            throw new IllegalArgumentException(
                    "Journal is unbalanced. Debits: "
                            + totalDebits + ", Credits: " + totalCredits);
        }

        JournalEntry entry = new JournalEntry(
                request.reference(),
                request.description(),
                request.currency().toUpperCase());

        for (JournalLineRequest line : request.lines()) {
            entry.addLine(new JournalLine(
                    line.accountCode(),
                    line.debit(),
                    line.credit()));
        }

        JournalEntry saved = journalEntryRepository.save(entry);

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<JournalResponse> getAll() {
        return journalEntryRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public JournalResponse getByReference(String reference) {
        JournalEntry entry = journalEntryRepository.findByReference(reference)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Journal entry not found: " + reference));

        return toResponse(entry);
    }

    @Transactional(readOnly = true)
    public AccountBalance getAccountBalance(LedgerAccountCode account) {

        long debits = journalLineRepository.getTotalDebits(account);
        long credits = journalLineRepository.getTotalCredits(account);

        return new AccountBalance(account, debits, credits, debits - credits);
    }

    private JournalResponse toResponse(JournalEntry entry) {

        List<JournalResponse.JournalLineResponse> lines = entry.getLines().stream()
                .map(line -> new JournalResponse.JournalLineResponse(
                        line.getAccountCode(),
                        line.getDebit(),
                        line.getCredit()))
                .toList();

        return new JournalResponse(
                entry.getId(),
                entry.getReference(),
                entry.getDescription(),
                entry.getCurrency(),
                entry.getCreatedAt(),
                lines);
    }

    public record AccountBalance(
            LedgerAccountCode account,
            long totalDebits,
            long totalCredits,
            long netDebitBalance) {
    }
}
