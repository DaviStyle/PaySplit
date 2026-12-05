package com.paysplit.allocation;

import com.paysplit.splitrule.SplitRule;
import com.paysplit.splitrule.SplitRuleRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AllocationService {

    private final AllocationEngine allocationEngine;
    private final SplitRuleRepository splitRuleRepository;

    public AllocationService(
            AllocationEngine allocationEngine,
            SplitRuleRepository splitRuleRepository) {
        this.allocationEngine = allocationEngine;
        this.splitRuleRepository = splitRuleRepository;
    }

    public AllocationResult calculate(Long salaryAmount) {

        List<SplitRule> rules = splitRuleRepository.findAll();

        return allocationEngine.calculate(
                salaryAmount,
                rules);
    }
}