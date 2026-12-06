package com.paysplit.payout;

import com.paysplit.common.ApiException;
import com.paysplit.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/payouts")
@Tag(name = "Payouts", description = "Beneficiary transfers and their live status (read-only: payouts are created by splits)")
public class PayoutController {

    private final PayoutRepository payouts;

    public PayoutController(PayoutRepository payouts) {
        this.payouts = payouts;
    }

    public record PayoutView(Long id, Long splitRunId, Long beneficiaryId, long amount, String currency,
                             String reference, PayoutStatus status, int attempts, Instant nextAttemptAt,
                             String lastError, Instant createdAt, Instant updatedAt) {
        public static PayoutView from(Payout p) {
            return new PayoutView(p.getId(), p.getSplitRunId(), p.getBeneficiaryId(), p.getAmount(), p.getCurrency(),
                    p.getReference(), p.getStatus(), p.getAttempts(), p.getNextAttemptAt(), p.getLastError(),
                    p.getCreatedAt(), p.getUpdatedAt());
        }
    }

    @GetMapping
    @Operation(summary = "My recent payouts")
    public List<PayoutView> list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return payouts.findByUserIdOrderByCreatedAtDesc(CurrentUser.id(),
                PageRequest.of(Math.max(0, page), Math.clamp(size, 1, 100))).stream().map(PayoutView::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Payout detail")
    public PayoutView get(@PathVariable Long id) {
        return payouts.findByIdAndUserId(id, CurrentUser.id()).map(PayoutView::from)
                .orElseThrow(() -> ApiException.notFound("Payout"));
    }
}
