package com.paysplit.payin;

import com.paysplit.audit.AuditService;
import com.paysplit.common.MoneyFormat;
import com.paysplit.common.PayCycle;
import com.paysplit.ledger.LedgerAccounts;
import com.paysplit.ledger.LedgerService;
import com.paysplit.ledger.Posting;
import com.paysplit.notification.NotificationService;
import com.paysplit.notification.NotificationType;
import com.paysplit.transaction.Direction;
import com.paysplit.transaction.TransactionRecorder;
import com.paysplit.transaction.TransactionStatus;
import com.paysplit.transaction.TransactionType;
import com.paysplit.user.User;
import com.paysplit.user.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/** Credits a confirmed salary pay-in to the user's salary account, exactly once. */
@Service
public class PayinService {

    private final PayinRepository payins;
    private final UserRepository users;
    private final LedgerAccounts accounts;
    private final LedgerService ledger;
    private final TransactionRecorder recorder;
    private final NotificationService notifications;
    private final AuditService audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public PayinService(PayinRepository payins, UserRepository users, LedgerAccounts accounts, LedgerService ledger,
                        TransactionRecorder recorder, NotificationService notifications, AuditService audit,
                        ApplicationEventPublisher events, Clock clock) {
        this.payins = payins;
        this.users = users;
        this.accounts = accounts;
        this.ledger = ledger;
        this.recorder = recorder;
        this.notifications = notifications;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Must only be called after the payment was independently verified with the provider.
     * Returns false when this pay-in was already recorded (duplicate webhook): nothing happens twice.
     */
    @Transactional
    public boolean recordConfirmedPayin(Long userId, String provider, String providerReference, long amount,
                                        String currency, String source) {
        if (payins.findByProviderAndProviderReference(provider, providerReference).isPresent()) {
            return false;
        }
        User user = users.findById(userId).orElseThrow();
        Instant now = Instant.now(clock);
        String cycle = PayCycle.keyFor(now, ZoneId.of(user.getTimezone()));
        Payin payin = payins.saveAndFlush(new Payin(userId, provider, providerReference, amount, currency, cycle, source,
                now, now)); // unique (provider, reference) stops a concurrent duplicate here

        String reference = "PAYIN-" + provider + "-" + providerReference;
        ledger.post(reference, "Salary received", currency, userId, List.of(
                Posting.debit(accounts.providerCash(currency), amount),
                Posting.credit(accounts.userSalary(userId, currency), amount)));
        recorder.record(userId, TransactionType.SALARY_RECEIVED, Direction.IN, amount, currency, TransactionStatus.SUCCESS,
                reference, "Salary received into your PaySplit account", null, null, null, null, null);
        audit.record(userId, "SALARY_RECEIVED", "PAYIN", payin.getId(), source + " amount=" + amount);
        notifications.notify(userId, NotificationType.SALARY_RECEIVED, "Salary received",
                MoneyFormat.format(amount, currency) + " arrived in your salary account. Your split rules will run now.", true);
        events.publishEvent(new SalaryReceivedEvent(userId, payin.getId()));
        return true;
    }
}
