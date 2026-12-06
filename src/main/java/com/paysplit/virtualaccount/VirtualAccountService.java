package com.paysplit.virtualaccount;

import com.paysplit.audit.AuditService;
import com.paysplit.common.ApiException;
import com.paysplit.kyc.EligibilityService;
import com.paysplit.kyc.KycApprovedEvent;
import com.paysplit.notification.NotificationService;
import com.paysplit.notification.NotificationType;
import com.paysplit.payment.PaymentProvider;
import com.paysplit.payment.ProviderEvent;
import com.paysplit.user.User;
import com.paysplit.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;
import java.time.Instant;

/** Provisions the dedicated salary account once KYC is approved (accounts require verified identity). */
@Service
public class VirtualAccountService {

    private static final Logger log = LoggerFactory.getLogger(VirtualAccountService.class);

    private final VirtualAccountRepository repository;
    private final UserRepository users;
    private final PaymentProvider payments;
    private final EligibilityService eligibility;
    private final NotificationService notifications;
    private final AuditService audit;
    private final Clock clock;
    private final com.paysplit.kyc.KycRepository kycRepository;
    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private VirtualAccountService self; // proxy, so provision() runs in its own transaction

    public VirtualAccountService(VirtualAccountRepository repository, UserRepository users, PaymentProvider payments,
                                 EligibilityService eligibility, NotificationService notifications, AuditService audit,
                                 com.paysplit.kyc.KycRepository kycRepository, Clock clock) {
        this.kycRepository = kycRepository;
        this.repository = repository;
        this.users = users;
        this.payments = payments;
        this.eligibility = eligibility;
        this.notifications = notifications;
        this.audit = audit;
        this.clock = clock;
    }

    @Async
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onKycApproved(KycApprovedEvent event) {
        try {
            provision(event.userId());
        } catch (Exception e) {
            log.warn("Salary account provisioning failed for user {}: {}", event.userId(), e.getMessage());
        }
    }

    @Transactional
    public VirtualAccount provision(Long userId) {
        eligibility.requireVerified(userId);
        User user = users.findById(userId).orElseThrow();
        Instant now = Instant.now(clock);
        VirtualAccount va = repository.findByUserId(userId)
                .orElseGet(() -> repository.save(new VirtualAccount(userId, payments.name(), now)));
        if (va.getStatus() == VirtualAccountStatus.ACTIVE) {
            return va;
        }
        var result = payments.createVirtualAccount(new PaymentProvider.VirtualAccountRequest(userId, user.getEmail(),
                user.getFirstName(), user.getLastName(), user.getPhone()));
        if (result.active()) {
            va.activate(result.customerCode(), result.accountNumber(), result.accountName(), result.bankName(), now);
            audit.record(userId, "SALARY_ACCOUNT_PROVISIONED", "VIRTUAL_ACCOUNT", va.getId(), payments.name());
            notifications.notify(userId, NotificationType.SALARY_ACCOUNT_READY, "Your salary account is ready",
                    "Share these details with your employer: " + result.bankName() + ", account number "
                            + result.accountNumber() + " (" + result.accountName() + ").", true);
        } else if (result.customerCode() != null) {
            va.pending(result.customerCode(), result.message(), now);
        } else {
            va.fail(result.message(), now);
        }
        return va;
    }

    /** Completes an asynchronous assignment (Paystack dedicatedaccount.assign.* webhooks). */
    @Transactional
    public void onProviderEvent(ProviderEvent event) {
        Instant now = Instant.now(clock);
        if (event instanceof ProviderEvent.VirtualAccountAssigned a) {
            repository.findByCustomerCode(a.customerCode()).ifPresent(va -> {
                if (va.getStatus() != VirtualAccountStatus.ACTIVE) {
                    va.activate(null, a.accountNumber(), a.accountName(), a.bankName(), now);
                    notifications.notify(va.getUserId(), NotificationType.SALARY_ACCOUNT_READY,
                            "Your salary account is ready", "Account number " + a.accountNumber() + " at " + a.bankName() + ".", true);
                }
            });
        } else if (event instanceof ProviderEvent.VirtualAccountFailed f) {
            repository.findByCustomerCode(f.customerCode()).ifPresent(va -> va.fail(f.reason(), now));
        }
    }

    /** Self-healing: retries provisioning for verified users whose account failed or is still pending. */
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 1_800_000, initialDelay = 60_000)
    public void retryMissing() {
        for (Long userId : kycRepository.findApprovedUserIds()) {
            var va = repository.findByUserId(userId);
            if (va.isPresent() && va.get().getStatus() == VirtualAccountStatus.ACTIVE) continue;
            try {
                self.provision(userId);
            } catch (Exception e) {
                log.warn("Provisioning retry failed for user {}: {}", userId, e.getClass().getSimpleName());
            }
        }
    }

    @Transactional(readOnly = true)
    public VirtualAccount get(Long userId) {
        return repository.findByUserId(userId).orElseThrow(() -> ApiException.notFound("Salary account"));
    }
}
