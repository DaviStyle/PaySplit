package com.paysplit.scheduler;

import com.paysplit.allocation.SplitExecutionService;
import com.paysplit.allocation.SplitRunRepository;
import com.paysplit.allocation.SplitTrigger;
import com.paysplit.common.ApiException;
import com.paysplit.common.MoneyFormat;
import com.paysplit.common.PayCycle;
import com.paysplit.notification.NotificationService;
import com.paysplit.notification.NotificationType;
import com.paysplit.payin.PayinRepository;
import com.paysplit.payout.PayoutService;
import com.paysplit.splitrule.SplitRuleRepository;
import com.paysplit.splitrule.SplitRuleStatus;
import com.paysplit.user.User;
import com.paysplit.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

/**
 * Time-based jobs. All of them are safe to run twice or on two instances: correctness comes from database
 * constraints and locks, not from the scheduler running exactly once.
 */
@Component
public class PayCycleScheduler {

    private static final Logger log = LoggerFactory.getLogger(PayCycleScheduler.class);

    private final UserRepository users;
    private final PayinRepository payins;
    private final SplitRunRepository runs;
    private final SplitRuleRepository rules;
    private final SplitExecutionService execution;
    private final PayoutService payouts;
    private final NotificationService notifications;
    private final Clock clock;

    public PayCycleScheduler(UserRepository users, PayinRepository payins, SplitRunRepository runs,
                             SplitRuleRepository rules, SplitExecutionService execution, PayoutService payouts,
                             NotificationService notifications, Clock clock) {
        this.users = users;
        this.payins = payins;
        this.runs = runs;
        this.rules = rules;
        this.execution = execution;
        this.payouts = payouts;
        this.notifications = notifications;
        this.clock = clock;
    }

    /**
     * Hourly catch-up ("missed run" handling): any user whose salary arrived this cycle, whose salary day has been
     * reached, and who has no split yet (e.g. the automatic run failed, or KYC/rules were completed later) is split now.
     */
    @Scheduled(cron = "${paysplit.scheduler.pay-cycle-cron}", zone = "${paysplit.default-timezone}")
    public void runDueSplits() {
        Instant now = Instant.now(clock);
        for (User u : users.findAll()) {
            ZoneId zone = ZoneId.of(u.getTimezone());
            String cycle = PayCycle.keyFor(now, zone);
            if (runs.existsByUserIdAndCycleKey(u.getId(), cycle) || payins.totalForCycle(u.getId(), cycle) == 0) {
                continue;
            }
            LocalDate today = LocalDate.ofInstant(now, zone);
            if (u.getSalaryDay() != null && today.isBefore(PayCycle.salaryDate(YearMonth.from(today), u.getSalaryDay()))) {
                continue;
            }
            try {
                execution.runCurrentCycle(u.getId(), SplitTrigger.SCHEDULED);
                log.info("Scheduled split executed for user {} cycle {}", u.getId(), cycle);
            } catch (ApiException e) {
                log.debug("Scheduled split skipped for user {}: {}", u.getId(), e.getCode());
            }
        }
    }

    /** Daily: remind users whose salary day is tomorrow that their split will run. */
    @Scheduled(cron = "${paysplit.scheduler.upcoming-cron}", zone = "${paysplit.default-timezone}")
    public void remindUpcoming() {
        Instant now = Instant.now(clock);
        for (User u : users.findBySalaryDayIsNotNull()) {
            LocalDate tomorrow = LocalDate.ofInstant(now, ZoneId.of(u.getTimezone())).plusDays(1);
            if (!tomorrow.equals(PayCycle.salaryDate(YearMonth.from(tomorrow), u.getSalaryDay()))) continue;
            long active = rules.countByUserIdAndStatus(u.getId(), SplitRuleStatus.ACTIVE);
            if (active == 0) continue;
            String extra = u.getExpectedSalaryAmount() == null ? ""
                    : " Expected salary: " + MoneyFormat.format(u.getExpectedSalaryAmount(), u.getCurrency()) + ".";
            notifications.notify(u.getId(), NotificationType.UPCOMING_SPLIT, "Salary split tomorrow",
                    "Your salary is expected tomorrow. " + active + " active rule(s) will run as soon as it arrives." + extra, true);
        }
    }

    /** Safety net for payouts: sends anything pending or due for retry. */
    @Scheduled(fixedDelayString = "${paysplit.scheduler.payout-dispatch-delay-ms}", initialDelay = 10_000)
    public void dispatchPayouts() {
        int n = payouts.dispatchDue();
        if (n > 0) log.info("Dispatched {} payout(s)", n);
    }
}
