package com.paysplit.reconciliation;

import com.paysplit.transaction.Transaction;
import com.paysplit.transaction.TransactionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class ReconciliationService {

    private final TransactionRepository transactionRepository;
    private final ReconciliationRepository reconciliationRepository;

    public ReconciliationService(
            TransactionRepository transactionRepository,
            ReconciliationRepository reconciliationRepository) {

        this.transactionRepository = transactionRepository;
        this.reconciliationRepository = reconciliationRepository;
    }

    @Transactional
    public ReconciliationResult reconcile(
            List<ExternalTransactionRequest> externalTransactions) {

        if (externalTransactions == null || externalTransactions.isEmpty()) {
            throw new IllegalArgumentException(
                    "External transactions cannot be empty");
        }

        List<Reconciliation> records = new ArrayList<>();

        Set<String> processedReferences = new HashSet<>();

        int matched = 0;
        int amountMismatches = 0;
        int currencyMismatches = 0;
        int missing = 0;
        int duplicates = 0;

        for (ExternalTransactionRequest external : externalTransactions) {

            String externalReference = external.reference().trim();
            String externalCurrency = external.currency().trim().toUpperCase();

            if (!processedReferences.add(externalReference)) {

                records.add(new Reconciliation(
                        externalReference,
                        null,
                        external.amount(),
                        null,
                        externalCurrency,
                        null,
                        ReconciliationStatus.DUPLICATE_EXTERNAL));

                duplicates++;
                continue;
            }

            Optional<Transaction> internalOptional = transactionRepository.findByReference(externalReference);

            if (internalOptional.isEmpty()) {

                records.add(new Reconciliation(
                        externalReference,
                        null,
                        external.amount(),
                        null,
                        externalCurrency,
                        null,
                        ReconciliationStatus.MISSING_INTERNAL));

                missing++;
                continue;
            }

            Transaction internal = internalOptional.get();

            String internalCurrency = internal.getCurrency().trim().toUpperCase();

            ReconciliationStatus status;

            if (!internalCurrency.equals(externalCurrency)) {

                status = ReconciliationStatus.CURRENCY_MISMATCH;
                currencyMismatches++;

            } else if (!internal.getAmount().equals(external.amount())) {

                status = ReconciliationStatus.AMOUNT_MISMATCH;
                amountMismatches++;

            } else {

                status = ReconciliationStatus.MATCHED;
                matched++;
            }

            records.add(new Reconciliation(
                    externalReference,
                    internal.getReference(),
                    external.amount(),
                    internal.getAmount(),
                    externalCurrency,
                    internalCurrency,
                    status));
        }

        reconciliationRepository.saveAll(records);

        return new ReconciliationResult(
                externalTransactions.size(),
                matched,
                amountMismatches,
                currencyMismatches,
                missing,
                duplicates,
                records);
    }

    public List<Reconciliation> getAllReconciliations() {
        return reconciliationRepository.findAll();
    }

    public List<Reconciliation> getByStatus(
            ReconciliationStatus status) {

        return reconciliationRepository.findByStatus(status);
    }
}