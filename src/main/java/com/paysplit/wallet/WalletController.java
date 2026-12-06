package com.paysplit.wallet;

import com.paysplit.security.CurrentUser;
import com.paysplit.wallet.WalletDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/wallets")
@Tag(name = "Wallets", description = "Purpose-based savings wallets. Balances are derived from the ledger.")
public class WalletController {

    private final WalletService service;

    public WalletController(WalletService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a wallet (allowed before KYC)")
    public WalletView create(@Valid @RequestBody CreateWalletRequest req) {
        return service.create(CurrentUser.id(), req);
    }

    @GetMapping
    @Operation(summary = "List my wallets with balances and target progress")
    public List<WalletView> list() {
        return service.list(CurrentUser.id());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Wallet detail")
    public WalletView get(@PathVariable Long id) {
        return service.get(CurrentUser.id(), id);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Rename, change category or target")
    public WalletView update(@PathVariable Long id, @Valid @RequestBody UpdateWalletRequest req) {
        return service.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an empty wallet that has no split rule")
    public void delete(@PathVariable Long id) {
        service.delete(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/withdraw")
    @Operation(summary = "Move money from this wallet back to the salary account (KYC required, idempotent)")
    public WalletView withdraw(@PathVariable Long id, @RequestHeader("Idempotency-Key") String idempotencyKey,
                               @Valid @RequestBody WithdrawRequest req) {
        return service.withdrawToSalary(CurrentUser.id(), id, req.amount(), idempotencyKey);
    }
}
