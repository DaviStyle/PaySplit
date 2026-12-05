package com.paysplit.transaction;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/wallet-transactions")
public class WalletTransactionController {

    private final WalletTransactionService walletTransactionService;

    public WalletTransactionController(
            WalletTransactionService walletTransactionService) {
        this.walletTransactionService = walletTransactionService;
    }

    @PostMapping("/{walletId}/credit")
    public Transaction creditWallet(
            @PathVariable Long walletId,
            @RequestParam Long amount) {

        return walletTransactionService.creditWallet(walletId, amount);
    }

    @PostMapping("/{walletId}/debit")
    public Transaction debitWallet(
            @PathVariable Long walletId,
            @RequestParam Long amount) {

        return walletTransactionService.debitWallet(walletId, amount);
    }

    @GetMapping("/{walletId}/history")
    public java.util.List<LedgerEntry> getWalletHistory(
            @PathVariable Long walletId) {

        return walletTransactionService.getWalletHistory(walletId);
    }
}