package com.paysplit.splitrule;

import com.paysplit.allocation.AllocationResult;
import com.paysplit.security.CurrentUser;
import com.paysplit.splitrule.SplitRuleDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Validated
@RequestMapping("/api/v1/split-rules")
@Tag(name = "Split rules", description = "Fixed (kobo) or percentage (basis points) rules, one per destination, run in priority order")
public class SplitRuleController {

    private final SplitRuleService service;

    public SplitRuleController(SplitRuleService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a rule (DRAFT by default; activate=true requires KYC)")
    public SplitRuleView create(@Valid @RequestBody CreateSplitRuleRequest req) {
        return service.create(CurrentUser.id(), req);
    }

    @GetMapping
    @Operation(summary = "List my rules in execution order")
    public List<SplitRuleView> list() {
        return service.list(CurrentUser.id());
    }

    @GetMapping("/preview")
    @Operation(summary = "Dry run: how a salary of `amount` kobo would be split. Moves no money.")
    public AllocationResult preview(@RequestParam @Positive @Max(100_000_000_000L) long amount,
                                    @RequestParam(defaultValue = "false") boolean includeDrafts) {
        return service.preview(CurrentUser.id(), amount, includeDrafts);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Rule detail")
    public SplitRuleView get(@PathVariable Long id) {
        return service.get(CurrentUser.id(), id);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Reconfigure a rule (name, type, amount, priority)")
    public SplitRuleView update(@PathVariable Long id, @Valid @RequestBody UpdateSplitRuleRequest req) {
        return service.update(CurrentUser.id(), id, req);
    }

    @PostMapping("/{id}/activate")
    @Operation(summary = "Activate a rule (KYC required; rejects over-allocation)")
    public SplitRuleView activate(@PathVariable Long id) {
        return service.activate(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/pause")
    @Operation(summary = "Pause a rule")
    public SplitRuleView pause(@PathVariable Long id) {
        return service.pause(CurrentUser.id(), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a rule")
    public void delete(@PathVariable Long id) {
        service.delete(CurrentUser.id(), id);
    }
}
