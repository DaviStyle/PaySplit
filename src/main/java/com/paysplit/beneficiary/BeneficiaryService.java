package com.paysplit.beneficiary;

import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class BeneficiaryService {

    private final BeneficiaryRepository beneficiaryRepository;

    public BeneficiaryService(BeneficiaryRepository beneficiaryRepository) {
        this.beneficiaryRepository = beneficiaryRepository;
    }

    public Beneficiary createBeneficiary(
            String name,
            String bankName,
            String bankCode,
            String accountNumber,
            String currency) {
        Beneficiary beneficiary = new Beneficiary(
                name,
                bankName,
                bankCode,
                accountNumber,
                currency);

        return beneficiaryRepository.save(beneficiary);
    }

    public List<Beneficiary> getAllBeneficiaries() {
        return beneficiaryRepository.findAll();
    }
}
