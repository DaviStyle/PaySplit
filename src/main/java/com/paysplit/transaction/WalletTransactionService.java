package com.paysplit.transaction;

import com.paysplit.wallet.Wallet;
import com.paysplit.wallet.WalletRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WalletTransactionService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public WalletTransactionService(
            WalletRepository walletRepository,
            TransactionRepository transactionRepository,
            LedgerEntryRepository ledgerEntryRepository) {

        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Transactional
    public Transaction creditWallet(Long walletId, Long amount) {

        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }

        Wallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new IllegalArgumentException("Wallet not found"));

        wallet.credit(amount);

        Transaction transaction = transactionRepository.save(
                new Transaction(
                        java.util.UUID.randomUUID().toString(),
                        "WALLET_CREDIT",
                        amount));

        LedgerEntry entry = new LedgerEntry(
                wallet.getId(),
                transaction.getReference(),
                "CREDIT",
                amount,
                wallet.getBalance());

        ledgerEntryRepository.save(entry);

        return transaction;
    }

    @Transactional
    public Transaction debitWallet(Long walletId, Long amount) {

        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }

        Wallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new IllegalArgumentException("Wallet not found"));

        wallet.debit(amount);

        Transaction transaction = transactionRepository.save(
                new Transaction(
                        java.util.UUID.randomUUID().toString(),
                        "WALLET_DEBIT",
                        amount));

        LedgerEntry entry = new LedgerEntry(
                wallet.getId(),
                transaction.getReference(),
                "DEBIT",
                amount,
                wallet.getBalance());

        ledgerEntryRepository.save(entry);

        return transaction;
    }

    public java.util.List<LedgerEntry> getWalletHistory(Long walletId) {

        if (!walletRepository.existsById(walletId)) {
            throw new IllegalArgumentException("Wallet not found");
        }

        return ledgerEntryRepository
                .findByWalletIdOrderByCreatedAtDesc(walletId);
    }
}
