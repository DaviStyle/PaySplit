package com.paysplit.ledger;

import com.paysplit.ledger.dto.JournalRequest;
import com.paysplit.ledger.dto.JournalResponse;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/ledger")
public class LedgerController {

    private final LedgerPostingService ledgerPostingService;

    public LedgerController(LedgerPostingService ledgerPostingService) {
        this.ledgerPostingService = ledgerPostingService;
    }

    @PostMapping("/journals")
    public JournalResponse postJournal(
            @RequestBody @Valid JournalRequest request) {

        return ledgerPostingService.post(request);
    }

    @GetMapping("/journals")
    public List<JournalResponse> getAllJournals() {
        return ledgerPostingService.getAll();
    }

    @GetMapping("/journals/{reference}")
    public JournalResponse getJournal(
            @PathVariable String reference) {

        return ledgerPostingService.getByReference(reference);
    }

    @GetMapping("/accounts/{account}/balance")
    public LedgerPostingService.AccountBalance getAccountBalance(
            @PathVariable LedgerAccountCode account) {

        return ledgerPostingService.getAccountBalance(account);
    }
}
