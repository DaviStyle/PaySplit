package com.paysplit.beneficiary;

import com.paysplit.audit.AuditService;
import com.paysplit.beneficiary.BeneficiaryDtos.*;
import com.paysplit.common.ApiException;
import com.paysplit.payment.PaymentProvider;
import com.paysplit.security.DataProtector;
import com.paysplit.splitrule.SplitRuleRepository;
import com.paysplit.user.User;
import com.paysplit.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class BeneficiaryService {

    private static final Logger log = LoggerFactory.getLogger(BeneficiaryService.class);

    private final BeneficiaryRepository repository;
    private final UserRepository users;
    private final SplitRuleRepository rules;
    private final PaymentProvider payments;
    private final DataProtector protector;
    private final AuditService audit;
    private final Clock clock;

    public BeneficiaryService(BeneficiaryRepository repository, UserRepository users, SplitRuleRepository rules,
                              PaymentProvider payments, DataProtector protector, AuditService audit, Clock clock) {
        this.repository = repository;
        this.users = users;
        this.rules = rules;
        this.payments = payments;
        this.protector = protector;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * Resolves the account name and registers the destination with the payment provider up front,
     * so a bad account number fails here (when the user can fix it) and not on salary day.
     */
    @Transactional
    public BeneficiaryView create(Long userId, CreateBeneficiaryRequest req) {
        User user = users.findById(userId).orElseThrow();
        String accountName = payments.resolveAccountName(req.accountNumber(), req.bankCode());
        String recipientCode;
        try {
            recipientCode = payments.createRecipient(accountName != null ? accountName : req.name().trim(),
                    req.accountNumber(), req.bankCode(), user.getCurrency());
        } catch (Exception e) {
            log.warn("Recipient registration failed: {}", e.getClass().getSimpleName());
            throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "BENEFICIARY_INVALID",
                    "We could not validate this bank account. Check the bank and account number.");
        }
        Beneficiary b = repository.save(new Beneficiary(userId, req.name().trim(), req.category(), req.bankName().trim(),
                req.bankCode(), protector.encrypt(req.accountNumber()),
                req.accountNumber().substring(req.accountNumber().length() - 4), accountName, user.getCurrency(),
                recipientCode, Instant.now(clock)));
        audit.record(userId, "BENEFICIARY_CREATED", "BENEFICIARY", b.getId(), "bank=" + req.bankCode());
        return view(b);
    }

    @Transactional(readOnly = true)
    public List<BeneficiaryView> list(Long userId) {
        return repository.findByUserIdAndActiveTrueOrderByCreatedAtAsc(userId).stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public BeneficiaryView get(Long userId, Long id) {
        return view(owned(userId, id));
    }

    /** Bank details are immutable: to change them, add a new beneficiary (keeps payout history accurate). */
    @Transactional
    public BeneficiaryView update(Long userId, Long id, UpdateBeneficiaryRequest req) {
        Beneficiary b = owned(userId, id);
        b.update(req.name() == null ? null : req.name().trim(), req.category(), Instant.now(clock));
        audit.record(userId, "BENEFICIARY_UPDATED", "BENEFICIARY", b.getId(), null);
        return view(b);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        Beneficiary b = owned(userId, id);
        if (rules.findByBeneficiaryId(b.getId()).isPresent()) {
            throw ApiException.conflict("BENEFICIARY_HAS_RULE", "Delete this beneficiary's split rule first");
        }
        b.deactivate(Instant.now(clock)); // soft delete: past payouts still reference it
        audit.record(userId, "BENEFICIARY_DELETED", "BENEFICIARY", b.getId(), null);
    }

    public Beneficiary owned(Long userId, Long id) {
        return repository.findByIdAndUserIdAndActiveTrue(id, userId).orElseThrow(() -> ApiException.notFound("Beneficiary"));
    }

    private BeneficiaryView view(Beneficiary b) {
        Long ruleId = rules.findByBeneficiaryId(b.getId()).map(r -> r.getId()).orElse(null);
        return new BeneficiaryView(b.getId(), b.getName(), b.getCategory(), b.getBankName(), b.getBankCode(),
                "******" + b.getAccountLast4(), b.getAccountName(), b.getCurrency(), ruleId, b.getCreatedAt());
    }
}
