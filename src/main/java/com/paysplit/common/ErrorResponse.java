package com.paysplit.common;

import java.time.Instant;
import java.util.Map;

/** The one error shape every endpoint returns. */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String code,
        String message,
        String path,
        Map<String, String> fieldErrors) {
}
