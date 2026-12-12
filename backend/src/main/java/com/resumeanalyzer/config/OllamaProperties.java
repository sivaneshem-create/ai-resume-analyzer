package com.resumeanalyzer.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.ollama")
public record OllamaProperties(
        boolean enabled,
        String baseUrl,
        String model,
        int timeoutSeconds,
        int generateTimeoutSeconds
) {
}
