package com.examreview.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Jwt jwt,
        Redis redis,
        String storageDir,
        String corsOrigins,
        Ai ai,
        Admin admin,
        Worker worker,
        String dbType
) {
    public record Jwt(String secret, int accessMinutes, int refreshDays) {}

    public record Redis(boolean enabled) {}

    public record Ai(String baseUrl, String token, int timeoutMs) {}

    public record Admin(String username, String password) {}

    public record Worker(boolean enabled, int delayMs, int maxAttempts, int timeoutSeconds) {}
}
