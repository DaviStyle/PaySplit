package com.paysplit.allocation;

import com.paysplit.splitrule.SplitRuleType;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure, deterministic split calculator: same input, same output, no database, no clock.
 *
 * <ol>
 *   <li><b>Order</b>: ascending priority, ties broken by creation time, then rule id. Fully deterministic.</li>
 *   <li><b>Percentages</b> are a share of the <i>salary</i> (not of what is left), in basis points, rounded
 *       <b>down</b> to the kobo. Rounding down means we can never allocate money that does not exist.</li>
 *   <li><b>All or nothing per rule</b>: if what is left cannot cover a rule in full, that rule gets 0 and is marked
 *       INSUFFICIENT_FUNDS; the engine keeps going, so a smaller lower-priority rule can still be paid.</li>
 *   <li><b>Remainder</b>: anything not allocated, including rounding dust, stays in the salary account.</li>
 * </ol>
 */
public final class AllocationEngine {

    public static final Comparator<RuleInput> ORDER = Comparator
            .comparingInt(RuleInput::priority)
            .thenComparingLong(RuleInput::createdAtEpochMs)
            .thenComparing(RuleInput::ruleId);

    private AllocationEngine() {
    }

    /**
     * @param salaryAmount    the salary pay-in the percentages are based on (minor units)
     * @param availableAmount what can actually be spent now (normally the salary account balance)
     */
    public static AllocationResult allocate(long salaryAmount, long availableAmount, List<RuleInput> rules) {
        if (salaryAmount < 0 || availableAmount < 0) {
            throw new IllegalArgumentException("Amounts must not be negative");
        }
        List<RuleInput> ordered = new ArrayList<>(rules);
        ordered.sort(ORDER);

        long remaining = availableAmount;
        List<AllocationItem> items = new ArrayList<>(ordered.size());
        for (RuleInput r : ordered) {
            long requested = requestedAmount(salaryAmount, r);
            AllocationOutcome outcome;
            long allocated = 0;
            if (requested == 0) {
                outcome = AllocationOutcome.ZERO_AMOUNT;
            } else if (requested <= remaining) {
                allocated = requested;
                remaining -= requested;
                outcome = AllocationOutcome.ALLOCATED;
            } else {
                outcome = AllocationOutcome.INSUFFICIENT_FUNDS;
            }
            items.add(new AllocationItem(r.ruleId(), r.name(), r.destinationType(), r.destinationId(), r.priority(),
                    requested, allocated, outcome));
        }
        long total = availableAmount - remaining;
        if (items.stream().mapToLong(AllocationItem::allocatedAmount).sum() != total) {
            throw new IllegalStateException("Allocation invariant broken");
        }
        boolean partial = items.stream().anyMatch(i -> i.outcome() == AllocationOutcome.INSUFFICIENT_FUNDS);
        return new AllocationResult(salaryAmount, availableAmount, total, remaining, partial, List.copyOf(items));
    }

    public static long requestedAmount(long salaryAmount, RuleInput r) {
        if (r.amount() < 0) throw new IllegalArgumentException("Rule amount must not be negative");
        if (r.type() == SplitRuleType.FIXED) {
            return r.amount();
        }
        if (r.amount() > 10_000) throw new IllegalArgumentException("Percentage above 100%");
        // BigInteger avoids overflow on huge salaries; integer division rounds down.
        return BigInteger.valueOf(salaryAmount).multiply(BigInteger.valueOf(r.amount()))
                .divide(BigInteger.valueOf(10_000)).longValueExact();
    }

    /**
     * Configuration-time check used when activating rules: percentages must not exceed 100%, and when the user has
     * told us their expected salary, fixed + percentage amounts must fit inside it.
     */
    public static void validateConfiguration(List<RuleInput> activeRules, Long expectedSalary) {
        long bp = activeRules.stream().filter(r -> r.type() == SplitRuleType.PERCENTAGE).mapToLong(RuleInput::amount).sum();
        if (bp > 10_000) {
            throw new IllegalArgumentException("Your percentage rules add up to more than 100%");
        }
        if (expectedSalary != null) {
            long total = activeRules.stream().mapToLong(r -> requestedAmount(expectedSalary, r)).sum();
            if (total > expectedSalary) {
                throw new IllegalArgumentException("Your active rules need " + total
                        + " but your expected salary is " + expectedSalary + " (amounts in kobo)");
            }
        }
    }
}
