package com.paysplit.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import com.paysplit.common.ErrorResponse;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI paySplitOpenApi(PaySplitProperties props) {
        return new OpenAPI()
                .info(new Info()
                        .title("PaySplit API")
                        .version("v1")
                        .description("""
                                Salary-splitting API. All amounts are integers in minor units (kobo for NGN): \
                                100000 means NGN 1,000.00. Percentages are basis points: 1000 means 10%.
                                Authenticate with POST /api/v1/auth/login, then send `Authorization: Bearer <accessToken>`.
                                Errors always use the ErrorResponse shape with a stable `code`.
                                Fields whose value is null are left out of responses (e.g. `targetAmount` on a wallet without a target)."""))
                .servers(List.of(new Server().url(props.publicBaseUrl())))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    /**
     * Documents the error side of the contract: the ErrorResponse schema and the error statuses each kind of
     * endpoint can return, so a frontend developer sees them in Swagger, not only the happy path.
     */
    @Bean
    OpenApiCustomizer errorResponses() {
        return openApi -> {
            ModelConverters.getInstance().readAll(ErrorResponse.class).forEach(openApi.getComponents()::addSchemas);
            Content error = new Content().addMediaType("application/json",
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/ErrorResponse")));
            openApi.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, op) -> {
                boolean isPublic = op.getSecurity() != null && op.getSecurity().isEmpty();
                Map<String, String> errors = new LinkedHashMap<>();
                if (op.getRequestBody() != null || (op.getParameters() != null && !op.getParameters().isEmpty())) {
                    errors.put("400", "Validation failed (code VALIDATION_FAILED, details in fieldErrors)");
                }
                if (path.startsWith("/api/v1/webhooks")) {
                    errors.put("401", "Invalid provider signature");
                    errors.put("500", "Processing failed; the provider will retry");
                } else if (!isPublic) {
                    errors.put("401", "Missing or expired access token (code UNAUTHORIZED)");
                    if (path.startsWith("/api/v1/admin")) errors.put("403", "Admin role required (code FORBIDDEN)");
                    if (path.contains("{")) errors.put("404", "Not found, or it belongs to another user (code NOT_FOUND)");
                    if (!method.name().equals("GET")) {
                        errors.put("409", "Conflicts with current state, e.g. SPLIT_ALREADY_RAN, LEDGER_REFERENCE_CONFLICT");
                        errors.put("422", "Business rule refused, e.g. KYC_REQUIRED, INSUFFICIENT_FUNDS, OVER_ALLOCATED");
                    }
                } else {
                    errors.put("429", "Too many requests from this IP (code RATE_LIMITED)");
                }
                errors.forEach((status, description) -> op.getResponses().putIfAbsent(status,
                        new ApiResponse().description(description).content(error)));
            }));
        };
    }
}
