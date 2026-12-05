package com.paysplit.transaction;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping
    public Transaction createTransaction(
            @RequestParam String type,
            @RequestParam Long amount) {
        return transactionService.createTransaction(type, amount);
    }

    @GetMapping
    public List<Transaction> getAllTransactions() {
        return transactionService.getAllTransactions();
    }

    @GetMapping("/{reference}")
    public Transaction getTransactionByReference(
            @PathVariable String reference) {
        return transactionService.getTransactionByReference(reference);
    }
}
