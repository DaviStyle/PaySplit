package com.paysplit.splitrule;

import com.paysplit.allocation.AllocationEngine;
import com.paysplit.allocation.AllocationResult;
import com.paysplit.allocation.RuleInput;
import com.paysplit.audit.AuditService;
import com.paysplit.beneficiary.BeneficiaryRepository;
import com.paysplit.common.ApiException;
import com.paysplit.kyc.EligibilityService;
import com.paysplit.splitrule.SplitRuleDtos.*;
import com.paysplit.user.UserRepository;
import com.paysplit.wallet.WalletRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class SplitRuleService {

    private final SplitRuleRepository repository;
    private final WalletRepository wallets;
    private final BeneficiaryRepository beneficiaries;
    private final UserRepository users;
    private final EligibilityService eligibility;
    private final AuditService audit;
    private final Clock clock;

    public SplitRuleService(SplitRuleRepository repository, WalletRepository wallets, BeneficiaryRepository beneficiaries,
                            UserRepository users, EligibilityService eligibility, AuditService audit, Clock clock) {
        this.repository = repository;
        this.wallets = wallets;
        this.beneficiaries = beneficiaries;
        this.users = users;
        this.eligibility = eligibility;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public SplitRuleView create(Long userId, CreateSplitRuleRequest req) {
        if (req.walletId() != null) {
            wallets.findByIdAndUserIdAndActiveTrue(req.walletId(), userId).orElseThrow(() -> ApiException.notFound("Wallet"));
            if (repository.findByWalletId(req.walletId()).isPresent()) {
                throw ApiException.conflict("DESTINATION_HAS_RULE", "This wallet already has a split rule. Edit that rule instead.");
            }
        } else {
            beneficiaries.findByIdAndUserIdAndActiveTrue(req.beneficiaryId(), userId).orElseThrow(() -> ApiException.notFound("Beneficiary"));
            if (repository.findByBeneficiaryId(req.beneficiaryId()).isPresent()) {
                throw ApiException.conflict("DESTINATION_HAS_RULE", "This beneficiary already has a split rule. Edit that rule instead.");
            }
        }
        SplitRule rule;
        try {
            rule = repository.saveAndFlush(new SplitRule(userId, req.name().trim(), req.type(), req.amount(),
                    req.walletId(), req.beneficiaryId(), req.priority(), Instant.now(clock)));
        } catch (DataIntegrityViolationException raced) {
            throw ApiException.conflict("DESTINATION_HAS_RULE", "This destination already has a split rule");
        }
        audit.record(userId, "SPLIT_RULE_CREATED", "SPLIT_RULE", rule.getId(), describe(rule));
        if (Boolean.TRUE.equals(req.activate())) {
            return activate(userId, rule.getId());
        }
        return view(rule);
    }

    @Transactional(readOnly = true)
    public List<SplitRuleView> list(Long userId) {
        return repository.findByUserIdOrderByPriorityAscCreatedAtAsc(userId).stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public SplitRuleView get(Long userId, Long id) {
        return view(owned(userId, id));
    }

    @Transactional
    public SplitRuleView update(Long userId, Long id, UpdateSplitRuleRequest req) {
        SplitRule rule = owned(userId, id);
        SplitRuleType newType = req.type() != null ? req.type() : rule.getType();
        long newAmount = req.amount() != null ? req.amount() : rule.getAmount();
        if (newType == SplitRuleType.PERCENTAGE && newAmount > 10_000) {
            throw ApiException.badRequest("INVALID_PERCENTAGE", "Percentage is in basis points and cannot exceed 10000 (100%)");
        }
        String before = describe(rule);
        rule.reconfigure(req.name() == null ? null : req.name().trim(), req.type(), req.amount(), req.priority(),
                Instant.now(clock));
        if (rule.getStatus() == SplitRuleStatus.ACTIVE) {
            validateActiveSet(userId);
        }
        audit.record(userId, "SPLIT_RULE_UPDATED", "SPLIT_RULE", rule.getId(), before + " -> " + describe(rule));
        return view(rule);
    }

    @Transactional
    public SplitRuleView activate(Long userId, Long id) {
        eligibility.requireVerified(userId);
        SplitRule rule = owned(userId, id);
        rule.changeStatus(SplitRuleStatus.ACTIVE, Instant.now(clock));
        validateActiveSet(userId);
        audit.record(userId, "SPLIT_RULE_ACTIVATED", "SPLIT_RULE", rule.getId(), describe(rule));
        return view(rule);
    }

    @Transactional
    public SplitRuleView pause(Long userId, Long id) {
        SplitRule rule = owned(userId, id);
        rule.changeStatus(SplitRuleStatus.PAUSED, Instant.now(clock));
        audit.record(userId, "SPLIT_RULE_PAUSED", "SPLIT_RULE", rule.getId(), null);
        return view(rule);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        SplitRule rule = owned(userId, id);
        repository.delete(rule);
        audit.record(userId, "SPLIT_RULE_DELETED", "SPLIT_RULE", id, describe(rule));
    }

    /** What would happen to a salary of {@code amount} with the current active rules. Moves no money. */
    @Transactional(readOnly = true)
    public AllocationResult preview(Long userId, long amount, boolean includeDrafts) {
        List<SplitRule> rules = repository.findByUserIdOrderByPriorityAscCreatedAtAsc(userId).stream()
                .filter(r -> r.getStatus() == SplitRuleStatus.ACTIVE || includeDrafts && r.getStatus() == SplitRuleStatus.DRAFT)
                .toList();
        return AllocationEngine.allocate(amount, amount, toInputs(rules));
    }

    public static List<RuleInput> toInputs(List<SplitRule> rules) {
        List<RuleInput> inputs = new ArrayList<>();
        for (SplitRule r : rules) {
            inputs.add(new RuleInput(r.getId(), r.getName(), r.getType(), r.getAmount(), r.getPriority(),
                    r.getCreatedAt().toEpochMilli(), r.destinationType(), r.destinationId()));
        }
        return inputs;
    }

    private void validateActiveSet(Long userId) {
        Long expected = users.findById(userId).orElseThrow().getExpectedSalaryAmount();
        try {
            AllocationEngine.validateConfiguration(
                    toInputs(repository.findByUserIdAndStatus(userId, SplitRuleStatus.ACTIVE)), expected);
        } catch (IllegalArgumentException e) {
            throw ApiException.unprocessable("OVER_ALLOCATED", e.getMessage());
        }
    }

    private SplitRule owned(Long userId, Long id) {
        return repository.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("Split rule"));
    }

    private SplitRuleView view(SplitRule r) {
        String destName = r.getWalletId() != null
                ? wallets.findById(r.getWalletId()).map(w -> w.getName()).orElse(null)
                : beneficiaries.findById(r.getBeneficiaryId()).map(b -> b.getName()).orElse(null);
        return new SplitRuleView(r.getId(), r.getName(), r.getType(), r.getAmount(), r.destinationType(),
                r.destinationId(), destName, r.getPriority(), r.getStatus(), r.getCreatedAt(), r.getUpdatedAt());
    }

    private static String describe(SplitRule r) {
        return r.getType() + ":" + r.getAmount() + "@p" + r.getPriority() + ":" + r.getStatus();
    }
}
