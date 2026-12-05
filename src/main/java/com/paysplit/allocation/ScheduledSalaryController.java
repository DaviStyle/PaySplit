package com.paysplit.allocation;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/scheduled-salaries")
public class ScheduledSalaryController {

    private final ScheduledSalaryService service;

    public ScheduledSalaryController(ScheduledSalaryService service) {
        this.service = service;
    }

    @PostMapping
    public ScheduledSalary scheduleSalary(
            @Valid @RequestBody ScheduledSalaryRequest request) {
        return service.scheduleSalary(request);
    }

    @GetMapping
    public List<ScheduledSalary> getAll() {
        return service.getAllScheduledSalaries();
    }

    @GetMapping("/pending")
    public List<ScheduledSalary> getPendingScheduledSalaries() {
        return service.getPendingScheduledSalaries();
    }
}