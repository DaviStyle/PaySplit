package com.paysplit.beneficiary;

import com.paysplit.beneficiary.BeneficiaryDtos.*;
import com.paysplit.payment.PaymentProvider;
import com.paysplit.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/beneficiaries")
@Tag(name = "Beneficiaries", description = "People or businesses that receive transfers. Account numbers are masked.")
public class BeneficiaryController {

    private final BeneficiaryService service;
    private final PaymentProvider payments;

    public BeneficiaryController(BeneficiaryService service, PaymentProvider payments) {
        this.service = service;
        this.payments = payments;
    }

    @GetMapping("/banks")
    @Operation(summary = "Supported banks and their codes")
    public List<PaymentProvider.Bank> banks() {
        return payments.listBanks();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a beneficiary; the account is validated with the payment provider")
    public BeneficiaryView create(@Valid @RequestBody CreateBeneficiaryRequest req) {
        return service.create(CurrentUser.id(), req);
    }

    @GetMapping
    @Operation(summary = "List my beneficiaries")
    public List<BeneficiaryView> list() {
        return service.list(CurrentUser.id());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Beneficiary detail")
    public BeneficiaryView get(@PathVariable Long id) {
        return service.get(CurrentUser.id(), id);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Rename or recategorise (bank details are immutable)")
    public BeneficiaryView update(@PathVariable Long id, @Valid @RequestBody UpdateBeneficiaryRequest req) {
        return service.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a beneficiary that has no split rule")
    public void delete(@PathVariable Long id) {
        service.delete(CurrentUser.id(), id);
    }
}
