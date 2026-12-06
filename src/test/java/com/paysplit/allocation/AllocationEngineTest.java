package com.paysplit.allocation;

import com.paysplit.splitrule.SplitRuleType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pure unit tests for the split maths. No Spring, no database. */
class AllocationEngineTest {

    private static RuleInput pct(long id, int bp, int priority) {
        return new RuleInput(id, "pct" + id, SplitRuleType.PERCENTAGE, bp, priority, id, "WALLET", id);
    }

    private static RuleInput fixed(long id, long amount, int priority) {
        return new RuleInput(id, "fixed" + id, SplitRuleType.FIXED, amount, priority, id, "WALLET", id);
    }

    @Test
    void briefExample_tithePlusFixedAmounts() {
        // ₦600,000 salary: 10% tithe, ₦100,000 to Mum, ₦200,000 to savings -> ₦240,000 stays in salary
        var r = AllocationEngine.allocate(60_000_000, 60_000_000,
                List.of(pct(1, 1000, 1), fixed(2, 10_000_000, 2), fixed(3, 20_000_000, 3)));
        assertThat(r.allocations()).extracting(AllocationItem::allocatedAmount)
                .containsExactly(6_000_000L, 10_000_000L, 20_000_000L);
        assertThat(r.remainingAmount()).isEqualTo(24_000_000);
        assertThat(r.partial()).isFalse();
    }

    @Test
    void percentagesRoundDown_dustStaysInSalary() {
        // 33.33% of 100 kobo = 33.33 -> 33; three rules = 99, 1 kobo remains
        var r = AllocationEngine.allocate(100, 100, List.of(pct(1, 3333, 1), pct(2, 3333, 2), pct(3, 3333, 3)));
        assertThat(r.totalAllocated()).isEqualTo(99);
        assertThat(r.remainingAmount()).isEqualTo(1);
        assertThat(r.totalAllocated() + r.remainingAmount()).isEqualTo(r.availableAmount());
    }

    @Test
    void priorityOrderDecidesWhoIsPaidWhenMoneyIsShort() {
        var r = AllocationEngine.allocate(10_000, 10_000, List.of(fixed(1, 8_000, 2), fixed(2, 5_000, 1), fixed(3, 2_000, 3)));
        // priority 1 (5,000) paid, priority 2 (8,000) cannot be covered, priority 3 (2,000) still paid
        assertThat(r.allocations()).extracting(AllocationItem::splitRuleId).containsExactly(2L, 1L, 3L);
        assertThat(r.allocations()).extracting(AllocationItem::outcome).containsExactly(
                AllocationOutcome.ALLOCATED, AllocationOutcome.INSUFFICIENT_FUNDS, AllocationOutcome.ALLOCATED);
        assertThat(r.remainingAmount()).isEqualTo(3_000);
        assertThat(r.partial()).isTrue();
    }

    @Test
    void tiesBrokenByCreationTimeThenId() {
        var a = new RuleInput(5L, "a", SplitRuleType.FIXED, 1, 1, 200, "WALLET", 1L);
        var b = new RuleInput(9L, "b", SplitRuleType.FIXED, 1, 1, 100, "WALLET", 1L);
        var c = new RuleInput(7L, "c", SplitRuleType.FIXED, 1, 1, 100, "WALLET", 1L);
        var r = AllocationEngine.allocate(10, 10, List.of(a, b, c));
        assertThat(r.allocations()).extracting(AllocationItem::splitRuleId).containsExactly(7L, 9L, 5L);
    }

    @Test
    void tinySalaryGivesZeroAmountNotNegative() {
        var r = AllocationEngine.allocate(5, 5, List.of(pct(1, 100, 1)));
        assertThat(r.allocations().getFirst().outcome()).isEqualTo(AllocationOutcome.ZERO_AMOUNT);
        assertThat(r.remainingAmount()).isEqualTo(5);
    }

    @Test
    void hugeSalaryDoesNotOverflow() {
        long big = Long.MAX_VALUE / 2;
        var r = AllocationEngine.allocate(big, big, List.of(pct(1, 10_000, 1)));
        assertThat(r.totalAllocated()).isEqualTo(big);
    }

    @Test
    void sameInputSameOutput() {
        var rules = List.of(pct(1, 1500, 2), fixed(2, 700, 1));
        assertThat(AllocationEngine.allocate(9_999, 9_999, rules)).isEqualTo(AllocationEngine.allocate(9_999, 9_999, rules));
    }

    @Test
    void configurationRejectsOverHundredPercent() {
        assertThatThrownBy(() -> AllocationEngine.validateConfiguration(List.of(pct(1, 6000, 1), pct(2, 5000, 2)), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("100%");
    }

    @Test
    void configurationRejectsRulesBiggerThanExpectedSalary() {
        assertThatThrownBy(() -> AllocationEngine.validateConfiguration(
                List.of(pct(1, 5000, 1), fixed(2, 60_000, 2)), 100_000L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void negativeAmountsRejected() {
        assertThatThrownBy(() -> AllocationEngine.allocate(-1, 0, List.of())).isInstanceOf(IllegalArgumentException.class);
    }
}
