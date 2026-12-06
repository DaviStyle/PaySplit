package com.paysplit.dashboard;

import com.paysplit.common.PayCycle;
import com.paysplit.ledger.LedgerAccounts;
import com.paysplit.ledger.LedgerService;
import com.paysplit.security.CurrentUser;
import com.paysplit.user.User;
import com.paysplit.user.UserRepository;
import com.paysplit.virtualaccount.VirtualAccount;
import com.paysplit.virtualaccount.VirtualAccountRepository;
import com.paysplit.virtualaccount.VirtualAccountService;
import com.paysplit.virtualaccount.VirtualAccountStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

@RestController
@RequestMapping("/api/v1/salary-account")
@Tag(name = "Salary account", description = "Dedicated virtual account that receives salary (provisioned after KYC)")
public class SalaryAccountController {

    private final VirtualAccountRepository repository;
    private final VirtualAccountService service;
    private final UserRepository users;
    private final LedgerAccounts accounts;
    private final LedgerService ledger;
    private final Clock clock;

    public SalaryAccountController(VirtualAccountRepository repository, VirtualAccountService service,
                                   UserRepository users, LedgerAccounts accounts, LedgerService ledger, Clock clock) {
        this.repository = repository;
        this.service = service;
        this.users = users;
        this.accounts = accounts;
        this.ledger = ledger;
        this.clock = clock;
    }

    public record SalaryAccountView(String status, String bankName, String accountNumber, String accountName,
                                    String message, long balance, String currency, Integer salaryDay,
                                    LocalDate nextExpectedSalaryDate) {}

    @GetMapping
    @Operation(summary = "My salary account details, balance and next expected salary date")
    public SalaryAccountView get() {
        User user = users.findById(CurrentUser.id()).orElseThrow();
        VirtualAccount va = repository.findByUserId(user.getId()).orElse(null);
        long balance = ledger.balance(accounts.userSalary(user.getId(), user.getCurrency()));
        String status = va == null ? "NOT_PROVISIONED" : va.getStatus().name();
        String message = va == null ? "Complete identity verification to get your salary account"
                : va.getStatus() == VirtualAccountStatus.ACTIVE ? null : va.getFailureReason();
        return new SalaryAccountView(status, va == null ? null : va.getBankName(), va == null ? null : va.getAccountNumber(),
                va == null ? null : va.getAccountName(), message, balance, user.getCurrency(), user.getSalaryDay(),
                nextSalaryDate(user, clock));
    }

    @PostMapping("/provision")
    @Operation(summary = "Retry provisioning (KYC required). Normally automatic after KYC approval.")
    public SalaryAccountView provision() {
        service.provision(CurrentUser.id());
        return get();
    }

    public static LocalDate nextSalaryDate(User user, Clock clock) {
        if (user.getSalaryDay() == null) return null;
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.of(user.getTimezone())));
        LocalDate thisMonth = PayCycle.salaryDate(YearMonth.from(today), user.getSalaryDay());
        return thisMonth.isBefore(today) ? PayCycle.salaryDate(YearMonth.from(today).plusMonths(1), user.getSalaryDay()) : thisMonth;
    }
}
