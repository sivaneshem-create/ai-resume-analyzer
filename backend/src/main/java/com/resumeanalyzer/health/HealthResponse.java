package com.resumeanalyzer.health;

import java.time.OffsetDateTime;
import java.util.List;

public record HealthResponse(
        String status,
        ApplicationStatus application,
        DatabaseStatus database,
        OllamaStatus ollama,
        OffsetDateTime timestamp
) {
    public record ApplicationStatus(
            String status,
            String name,
            String phase
    ) {}

    public record DatabaseStatus(
            String status,
            String engine,
            String message
    ) {}

    public record OllamaStatus(
            String status,
            String baseUrl,
            String configuredModel,
            boolean modelAvailable,
            List<String> availableModels,
            String message
    ) {}
}
