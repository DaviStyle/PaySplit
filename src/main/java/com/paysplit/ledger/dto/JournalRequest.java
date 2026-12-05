package com.paysplit.ledger.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.List;

public record JournalRequest(

        @NotBlank String reference,

        @NotBlank String description,

        @NotBlank @Pattern(regexp = "[A-Za-z]{3}") String currency,

        @NotEmpty List<@Valid @NotNull JournalLineRequest> lines

) {
}
