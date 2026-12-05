package com.paysplit.allocation;

import com.paysplit.beneficiary.BeneficiaryRepository;
import com.paysplit.payout.PayoutService;
import com.paysplit.transaction.WalletTransactionService;
import com.paysplit.wallet.WalletRepository;

import com.paysplit.ledger.LedgerAccountCode;
import com.paysplit.ledger.LedgerPostingService;
import com.paysplit.ledger.dto.JournalRequest;
import com.paysplit.ledger.dto.JournalLineRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SalaryProcessingService {

    private final AllocationService allocationService;
    private final WalletTransactionService walletTransactionService;
    private final WalletRepository walletRepository;
    private final PayoutService payoutService;
    private final BeneficiaryRepository beneficiaryRepository;
    private final SalaryProcessingRecordRepository processingRecordRepository;
    private final ProcessedSalaryEventRepository eventRepository;
    private final LedgerPostingService ledgerPostingService;

    public SalaryProcessingService(
            AllocationService allocationService,
            WalletTransactionService walletTransactionService,
            WalletRepository walletRepository,
            PayoutService payoutService,
            BeneficiaryRepository beneficiaryRepository,
            SalaryProcessingRecordRepository processingRecordRepository,
            ProcessedSalaryEventRepository eventRepository,
            LedgerPostingService ledgerPostingService) {

        this.allocationService = allocationService;
        this.walletTransactionService = walletTransactionService;
        this.walletRepository = walletRepository;
        this.payoutService = payoutService;
        this.beneficiaryRepository = beneficiaryRepository;
        this.processingRecordRepository = processingRecordRepository;
        this.eventRepository = eventRepository;
        this.ledgerPostingService = ledgerPostingService;
    }

    @Transactional
    public AllocationResult processSalary(
            Long salaryAmount,
            String idempotencyKey,
            String eventId) {

        if (salaryAmount == null || salaryAmount <= 0) {
            throw new IllegalArgumentException(
                    "Salary amount must be positive");
        }

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Idempotency key is required");
        }

        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException(
                    "Salary event ID is required");
        }

        // Check provider event idempotency.
        var existingEvent = eventRepository.findByEventId(eventId);

        if (existingEvent.isPresent()) {

            ProcessedSalaryEvent salaryEvent = existingEvent.get();

            if (!salaryEvent.getAmount().equals(salaryAmount)) {
                throw new IllegalArgumentException(
                        "Event ID already used with a different salary amount");
            }

            if ("COMPLETED".equals(salaryEvent.getStatus())) {
                return allocationService.calculate(salaryAmount);
            }

            throw new IllegalArgumentException(
                    "Salary event is already being processed");
        }

        // Check request idempotency.
        var existingRecord = processingRecordRepository
                .findByIdempotencyKey(idempotencyKey);

        if (existingRecord.isPresent()) {

            SalaryProcessingRecord record = existingRecord.get();

            if (!record.getSalaryAmount().equals(salaryAmount)) {
                throw new IllegalArgumentException(
                        "Idempotency key already used with a different salary amount");
            }

            if ("COMPLETED".equals(record.getStatus())) {
                return allocationService.calculate(salaryAmount);
            }

            throw new IllegalArgumentException(
                    "This salary processing request is already in progress");
        }

        // Register provider event.
        ProcessedSalaryEvent salaryEvent = new ProcessedSalaryEvent(eventId, salaryAmount);

        eventRepository.saveAndFlush(salaryEvent);

        // Register idempotency key.
        SalaryProcessingRecord record = new SalaryProcessingRecord(idempotencyKey, salaryAmount);

        processingRecordRepository.saveAndFlush(record);

        // Calculate salary distribution.
        AllocationResult result = allocationService.calculate(salaryAmount);

        // Execute allocations.
        for (AllocationItem item : result.allocations()) {

            if ("WALLET".equalsIgnoreCase(item.destinationType())) {

                if (!walletRepository.existsById(item.destinationId())) {
                    throw new IllegalArgumentException(
                            "Wallet not found: " + item.destinationId());
                }

                // WalletTransactionService creates its own
                // balanced journal entry atomically.
                walletTransactionService.creditWallet(
                        item.destinationId(),
                        item.allocatedAmount());

            } else if ("BENEFICIARY".equalsIgnoreCase(item.destinationType())) {

                if (!beneficiaryRepository.existsById(item.destinationId())) {
                    throw new IllegalArgumentException(
                            "Beneficiary not found: " + item.destinationId());
                }

                // Create beneficiary payout.
                payoutService.createPayout(
                        item.destinationId(),
                        item.allocatedAmount());

                // Journal beneficiary payable.
                String journalReference = "SALARY-BENEFICIARY-" + eventId
                        + "-" + item.destinationId();

                JournalRequest journalRequest = new JournalRequest(
                        journalReference,
                        "Salary beneficiary allocation",
                        "NGN",
                        List.of(
                                new JournalLineRequest(
                                        LedgerAccountCode.PAYMENTS_CLEARING,
                                        item.allocatedAmount(),
                                        0L),
                                new JournalLineRequest(
                                        LedgerAccountCode.BENEFICIARY_PAYABLE,
                                        0L,
                                        item.allocatedAmount())));

                ledgerPostingService.post(journalRequest);
            }
        }

        // Mark records completed.
        record.markCompleted();
        processingRecordRepository.save(record);

        salaryEvent.markCompleted();
        eventRepository.save(salaryEvent);

        return result;
    }
}