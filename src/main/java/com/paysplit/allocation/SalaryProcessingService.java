package com.paysplit.allocation;

import com.paysplit.transaction.WalletTransactionService;
import com.paysplit.wallet.WalletRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SalaryProcessingService {

    private final AllocationService allocationService;
    private final WalletTransactionService walletTransactionService;
    private final WalletRepository walletRepository;
    private final SalaryProcessingRecordRepository recordRepository;

    public SalaryProcessingService(
            AllocationService allocationService,
            WalletTransactionService walletTransactionService,
            WalletRepository walletRepository,
            SalaryProcessingRecordRepository recordRepository) {

        this.allocationService = allocationService;
        this.walletTransactionService = walletTransactionService;
        this.walletRepository = walletRepository;
        this.recordRepository = recordRepository;
    }

    @Transactional
    public AllocationResult processSalary(Long salaryAmount, String idempotencyKey) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Idempotency-Key is required");
        }

        var existing = recordRepository.findByIdempotencyKey(idempotencyKey);

        if (existing.isPresent()) {
            SalaryProcessingRecord record = existing.get();

            if (!record.getSalaryAmount().equals(salaryAmount)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key already used with a different salary amount");
            }

            if ("COMPLETED".equals(record.getStatus())) {
                return allocationService.calculate(salaryAmount);
            }

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Salary request is already processing");
        }

        SalaryProcessingRecord record = new SalaryProcessingRecord(idempotencyKey, salaryAmount);

        recordRepository.saveAndFlush(record);

        AllocationResult result = allocationService.calculate(salaryAmount);

        for (AllocationItem item : result.allocations()) {

            if ("WALLET".equals(item.destinationType())) {

                if (!walletRepository.existsById(item.destinationId())) {
                    throw new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Wallet not found: " + item.destinationId());
                }

                walletTransactionService.creditWallet(
                        item.destinationId(),
                        item.allocatedAmount());
            }
        }

        record.markCompleted();
        recordRepository.save(record);

        return result;
    }
}