package com.paysplit.ledger.dto;

import com.paysplit.ledger.LedgerAccountCode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record JournalLineRequest(

        @NotNull LedgerAccountCode accountCode,

        @NotNull @PositiveOrZero Long debit,

        @NotNull @PositiveOrZero Long credit

) {
}
