package com.paysplit.ledger.dto;

import com.paysplit.ledger.LedgerAccountCode;

import java.time.LocalDateTime;
import java.util.List;

public record JournalResponse(

        Long id,
        String reference,
        String description,
        String currency,
        LocalDateTime createdAt,
        List<JournalLineResponse> lines

) {

    public record JournalLineResponse(
            LedgerAccountCode accountCode,
            Long debit,
            Long credit) {
    }
}
