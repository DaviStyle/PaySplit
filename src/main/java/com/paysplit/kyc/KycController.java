package com.paysplit.kyc;

import com.paysplit.kyc.KycDtos.*;
import com.paysplit.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/kyc")
@Tag(name = "KYC", description = "Identity verification (BVN or NIN) plus selfie liveness. Gates all money movement.")
public class KycController {

    private final KycService kyc;

    public KycController(KycService kyc) {
        this.kyc = kyc;
    }

    @GetMapping
    @Operation(summary = "My verification status and next step")
    public KycView status() {
        return kyc.status(CurrentUser.id());
    }

    @PostMapping("/identity")
    @Operation(summary = "Step 1: verify a BVN or NIN with the provider (Nigeria: Dojah)")
    public KycView identity(@Valid @RequestBody IdentityRequest req) {
        return kyc.submitIdentity(CurrentUser.id(), req);
    }

    @PostMapping("/liveness")
    @Operation(summary = "Step 2: selfie liveness and face match against the ID photo")
    public KycView liveness(@Valid @RequestBody LivenessRequest req) {
        return kyc.submitLiveness(CurrentUser.id(), req);
    }
}
