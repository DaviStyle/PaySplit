package com.paysplit.reconciliation;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reconciliation")
public class ReconciliationController {

    private final ReconciliationService service;

    public ReconciliationController(ReconciliationService service) {
        this.service = service;
    }

    @PostMapping
    public ReconciliationResult reconcile(
            @RequestBody List<@Valid ExternalTransactionRequest> request) {

        return service.reconcile(request);
    }

    @GetMapping
    public List<Reconciliation> getAll() {
        return service.getAllReconciliations();
    }

    @GetMapping("/status/{status}")
    public List<Reconciliation> getByStatus(
            @PathVariable ReconciliationStatus status) {

        return service.getByStatus(status);
    }
}