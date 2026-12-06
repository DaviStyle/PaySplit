package com.paysplit.allocation;

import com.paysplit.splitrule.SplitRuleType;

/**
 * Engine input for one active rule. Plain data: the engine has no JPA, Spring or provider types,
 * so it can be tested and reasoned about on its own.
 */
public record RuleInput(Long ruleId, String name, SplitRuleType type, long amount, int priority,
                        long createdAtEpochMs, String destinationType, Long destinationId) {}
