package com.paysplit.allocation;

import com.paysplit.allocation.SplitDtos.SplitRunView;
import com.paysplit.common.ApiException;
import com.paysplit.common.PageResponse;
import com.paysplit.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/splits")
@Tag(name = "Splits", description = "Split executions. Each pay cycle (month) is split at most once.")
public class SplitController {

    private final SplitExecutionService execution;
    private final SplitRunRepository runs;

    public SplitController(SplitExecutionService execution, SplitRunRepository runs) {
        this.execution = execution;
        this.runs = runs;
    }

    @PostMapping("/run-now")
    @Operation(summary = "Run my split for this month now (409 SPLIT_ALREADY_RAN if this month was already split)")
    public SplitRunView runNow() {
        return SplitRunView.from(execution.runCurrentCycle(CurrentUser.id(), SplitTrigger.MANUAL));
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "My split history, newest first")
    public PageResponse<SplitRunView> list(@RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "12") int size) {
        return PageResponse.of(runs.findByUserIdOrderByCreatedAtDesc(CurrentUser.id(),
                PageRequest.of(Math.max(0, page), Math.clamp(size, 1, 100))), SplitRunView::from);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @Operation(summary = "One split run with every rule's outcome")
    public SplitRunView get(@PathVariable Long id) {
        return runs.findByIdAndUserId(id, CurrentUser.id()).map(SplitRunView::from)
                .orElseThrow(() -> ApiException.notFound("Split run"));
    }
}
