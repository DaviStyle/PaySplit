package com.paysplit.kyc;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record KycRequest(

        @NotBlank @Pattern(regexp = "\\d{11}", message = "NIN must contain 11 digits") String nin,

        @NotBlank @Pattern(regexp = "\\d{11}", message = "BVN must contain 11 digits") String bvn

) {
}