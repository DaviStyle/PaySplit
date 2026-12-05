package com.paysplit.transaction;

import com.paysplit.ledger.LedgerAccountCode;
import com.paysplit.ledger.LedgerPostingService;
import com.paysplit.ledger.dto.JournalRequest;
import com.paysplit.ledger.dto.JournalLineRequest;
import com.paysplit.wallet.Wallet;
import com.paysplit.wallet.WalletRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class WalletTransactionService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final LedgerPostingService ledgerPostingService;

    public WalletTransactionService(
            WalletRepository walletRepository,
            TransactionRepository transactionRepository,
            LedgerEntryRepository ledgerEntryRepository,
            LedgerPostingService ledgerPostingService) {

        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.ledgerPostingService = ledgerPostingService;
    }

    @Transactional
    public Transaction creditWallet(Long walletId, Long amount) {

        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException(
                    "Amount must be greater than zero");
        }

        Wallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Wallet not found"));

        wallet.credit(amount);

        String reference = UUID.randomUUID().toString();

        Transaction transaction = transactionRepository.save(
                new Transaction(
                        reference,
                        "WALLET_CREDIT",
                        amount));

        LedgerEntry entry = new LedgerEntry(
                wallet.getId(),
                reference,
                "CREDIT",
                amount,
                wallet.getBalance());

        ledgerEntryRepository.save(entry);

        JournalRequest journalRequest = new JournalRequest(
                reference,
                "Wallet credit",
                "NGN",
                List.of(
                        new JournalLineRequest(
                                LedgerAccountCode.PAYMENTS_CLEARING,
                                amount,
                                0L),
                        new JournalLineRequest(
                                LedgerAccountCode.USER_WALLET_LIABILITY,
                                0L,
                                amount)));

        ledgerPostingService.post(journalRequest);

        return transaction;
    }

    @Transactional
    public Transaction debitWallet(Long walletId, Long amount) {

        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException(
                    "Amount must be greater than zero");
        }

        Wallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Wallet not found"));

        wallet.debit(amount);

        String reference = UUID.randomUUID().toString();

        Transaction transaction = transactionRepository.save(
                new Transaction(
                        reference,
                        "WALLET_DEBIT",
                        amount));

        LedgerEntry entry = new LedgerEntry(
                wallet.getId(),
                reference,
                "DEBIT",
                amount,
                wallet.getBalance());

        ledgerEntryRepository.save(entry);

        JournalRequest journalRequest = new JournalRequest(
                reference,
                "Wallet debit",
                "NGN",
                List.of(
                        new JournalLineRequest(
                                LedgerAccountCode.USER_WALLET_LIABILITY,
                                amount,
                                0L),
                        new JournalLineRequest(
                                LedgerAccountCode.PAYMENTS_CLEARING,
                                0L,
                                amount)));

        ledgerPostingService.post(journalRequest);

        return transaction;
    }

    @Transactional(readOnly = true)
    public List<LedgerEntry> getWalletHistory(Long walletId) {

        if (!walletRepository.existsById(walletId)) {
            throw new IllegalArgumentException(
                    "Wallet not found");
        }

        return ledgerEntryRepository
                .findByWalletIdOrderByCreatedAtDesc(walletId);
    }
}