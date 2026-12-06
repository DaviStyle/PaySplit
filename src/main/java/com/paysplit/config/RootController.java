package com.paysplit.config;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Hidden
@RestController
public class RootController {

    @GetMapping("/")
    public Map<String, String> root() {
        return Map.of("name", "PaySplit API", "docs", "/swagger-ui.html", "openapi", "/v3/api-docs", "health", "/actuator/health");
    }
}
