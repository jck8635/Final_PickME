package com.pickme.common;

import java.util.Map;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final Environment environment;

    public HealthController(Environment environment) {
        this.environment = environment;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of(
                "service", "pickme-backend",
                "status", "ok");
    }

    @GetMapping("/health/test-environment")
    public Map<String, Boolean> testEnvironment() {

        boolean isDev = environment.acceptsProfiles(
                Profiles.of("dev"));

        boolean isProd = environment.acceptsProfiles(
                Profiles.of("prod"));

        return Map.of(
                "testAllowed", isDev && !isProd);
    }
}
