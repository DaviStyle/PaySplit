package com.paysplit.splitrule;

import com.paysplit.wallet.WalletRepository;
import com.paysplit.beneficiary.BeneficiaryRepository;

import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.List;

@Service
public class SplitRuleService {

    private final SplitRuleRepository splitRuleRepository;
    private final WalletRepository walletRepository;
    private final BeneficiaryRepository beneficiaryRepository;

    public SplitRuleService(
            SplitRuleRepository splitRuleRepository,
            WalletRepository walletRepository,
            BeneficiaryRepository beneficiaryRepository) {
        this.splitRuleRepository = splitRuleRepository;
        this.walletRepository = walletRepository;
        this.beneficiaryRepository = beneficiaryRepository;
    }

    public SplitRuleResponse createSplitRule(CreateSplitRuleRequest request) {

        boolean hasWallet = request.walletId() != null;
        boolean hasBeneficiary = request.beneficiaryId() != null;

        if (hasWallet == hasBeneficiary) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A split rule must target exactly one wallet or beneficiary");
        }

        if (hasWallet && !walletRepository.existsById(request.walletId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Wallet not found");
        }

        if (hasBeneficiary &&
                !beneficiaryRepository.existsById(request.beneficiaryId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Beneficiary not found");
        }

        if (request.type() == SplitRuleType.PERCENTAGE
                && request.amount() > 10000) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Percentage cannot exceed 100% (10000 basis points)");
        }

        SplitRule splitRule = new SplitRule(
                request.name(),
                request.type(),
                request.amount(),
                request.walletId(),
                request.beneficiaryId());

        SplitRule savedRule = splitRuleRepository.save(splitRule);

        return SplitRuleResponse.from(savedRule);
    }

    public List<SplitRuleResponse> getAllSplitRules() {

        return splitRuleRepository.findAll()
                .stream()
                .map(SplitRuleResponse::from)
                .toList();
    }

    public void deleteSplitRule(Long id) {

        if (!splitRuleRepository.existsById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Split rule not found");
        }

        splitRuleRepository.deleteById(id);
    }
}