package com.paysplit.allocation;

import com.paysplit.splitrule.SplitRule;
import com.paysplit.splitrule.SplitRuleType;
import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

@Component
public class AllocationEngine {

    public AllocationResult calculate(
            Long salaryAmount,
            List<SplitRule> rules) {

        if (salaryAmount == null || salaryAmount <= 0) {
            throw new IllegalArgumentException(
                    "Salary must be greater than zero");
        }

        List<AllocationItem> allocations = new ArrayList<>();
        long totalAllocated = 0;

        for (SplitRule rule : rules) {

            if (!rule.isActive()) {
                continue;
            }

            long allocatedAmount;

            if (rule.getType() == SplitRuleType.FIXED) {
                allocatedAmount = rule.getAmount();

            } else if (rule.getType() == SplitRuleType.PERCENTAGE) {

                allocatedAmount = BigInteger.valueOf(salaryAmount)
                        .multiply(BigInteger.valueOf(rule.getAmount()))
                        .divide(BigInteger.valueOf(10000))
                        .longValueExact();

            } else {
                throw new IllegalArgumentException(
                        "Unsupported split rule type");
            }

            totalAllocated = Math.addExact(
                    totalAllocated,
                    allocatedAmount);

            String destinationType;
            Long destinationId;

            if (rule.getWalletId() != null) {
                destinationType = "WALLET";
                destinationId = rule.getWalletId();
            } else {
                destinationType = "BENEFICIARY";
                destinationId = rule.getBeneficiaryId();
            }

            allocations.add(new AllocationItem(
                    rule.getId(),
                    rule.getName(),
                    destinationType,
                    destinationId,
                    allocatedAmount));
        }

        if (totalAllocated > salaryAmount) {
            throw new IllegalArgumentException(
                    "Split rules allocate more than the available salary");
        }

        long remainingAmount = salaryAmount - totalAllocated;

        return new AllocationResult(
                salaryAmount,
                totalAllocated,
                remainingAmount,
                allocations);
    }
}
