package com.paysplit.allocation;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ScheduledSalaryRunner {

    private final ScheduledSalaryService scheduledSalaryService;

    public ScheduledSalaryRunner(
            ScheduledSalaryService scheduledSalaryService) {
        this.scheduledSalaryService = scheduledSalaryService;
    }

    @Scheduled(fixedRate = 60000)
    public void executeScheduledSalaries() {
        scheduledSalaryService.executeDueSalaries();
    }
}
