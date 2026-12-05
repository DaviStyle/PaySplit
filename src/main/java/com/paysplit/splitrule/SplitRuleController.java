package com.paysplit.splitrule;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/split-rules")
public class SplitRuleController {

    private final SplitRuleService splitRuleService;

    public SplitRuleController(SplitRuleService splitRuleService) {
        this.splitRuleService = splitRuleService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SplitRuleResponse createSplitRule(
            @Valid @RequestBody CreateSplitRuleRequest request) {
        return splitRuleService.createSplitRule(request);
    }

    @GetMapping
    public List<SplitRuleResponse> getAllSplitRules() {
        return splitRuleService.getAllSplitRules();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSplitRule(@PathVariable Long id) {
        splitRuleService.deleteSplitRule(id);
    }
}
