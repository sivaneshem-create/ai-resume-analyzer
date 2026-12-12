package com.resumeanalyzer.health;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumeanalyzer.config.OllamaProperties;
import com.resumeanalyzer.health.HealthResponse.ApplicationStatus;
import com.resumeanalyzer.health.HealthResponse.DatabaseStatus;
import com.resumeanalyzer.health.HealthResponse.OllamaStatus;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class HealthService {

    private final DataSource dataSource;
    private final OllamaProperties ollamaProperties;
    private final ObjectMapper objectMapper;
    private final String applicationName;
    private final HttpClient httpClient;

    public HealthService(
            DataSource dataSource,
            OllamaProperties ollamaProperties,
            ObjectMapper objectMapper,
            @Value("${spring.application.name:ai-resume-analyzer}") String applicationName) {
        this.dataSource = dataSource;
        this.ollamaProperties = ollamaProperties;
        this.objectMapper = objectMapper;
        this.applicationName = applicationName;
        int timeoutSeconds = Math.max(1, ollamaProperties.timeoutSeconds());
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(timeoutSeconds))
                .build();
    }

    public HealthResponse getHealth() {
        ApplicationStatus appStatus = new ApplicationStatus("UP", applicationName, "Phase 1");
        DatabaseStatus dbStatus = checkDatabase();
        OllamaStatus ollamaStatus = checkOllama();

        String overall = "UP".equals(dbStatus.status()) ? "UP" : "DEGRADED";
        return new HealthResponse(overall, appStatus, dbStatus, ollamaStatus, OffsetDateTime.now());
    }

    private DatabaseStatus checkDatabase() {
        try (Connection connection = dataSource.getConnection()) {
            if (connection.isValid(2)) {
                DatabaseMetaData metaData = connection.getMetaData();
                String engine = metaData.getDatabaseProductName() + " " + metaData.getDatabaseProductVersion();
                return new DatabaseStatus("UP", engine, "Database connection verified");
            }
            return new DatabaseStatus("DOWN", "Unknown", "Connection validation returned false");
        } catch (Exception ex) {
            return new DatabaseStatus("DOWN", "PostgreSQL", "Unavailable: " + ex.getMessage());
        }
    }

    private OllamaStatus checkOllama() {
        if (!ollamaProperties.enabled()) {
            return new OllamaStatus(
                    "DISABLED",
                    ollamaProperties.baseUrl(),
                    ollamaProperties.model(),
                    false,
                    List.of(),
                    "Ollama integration is disabled by configuration"
            );
        }

        String baseUrl = ollamaProperties.baseUrl().replaceAll("/+$", "");
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/tags"))
                    .timeout(Duration.ofSeconds(Math.max(1, ollamaProperties.timeoutSeconds())))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                List<String> models = extractModelNames(response.body());
                boolean modelAvailable = models.stream()
                        .anyMatch(name -> name.equalsIgnoreCase(ollamaProperties.model())
                                || name.startsWith(ollamaProperties.model() + ":"));
                String message = modelAvailable
                        ? "Ollama reachable and configured model is installed"
                        : "Ollama reachable; configured model not installed (run: ollama pull " + ollamaProperties.model() + ")";
                return new OllamaStatus(
                        "UP",
                        ollamaProperties.baseUrl(),
                        ollamaProperties.model(),
                        modelAvailable,
                        models,
                        message
                );
            }
            return new OllamaStatus(
                    "UNAVAILABLE",
                    ollamaProperties.baseUrl(),
                    ollamaProperties.model(),
                    false,
                    List.of(),
                    "Ollama returned HTTP " + response.statusCode()
            );
        } catch (Exception ex) {
            return new OllamaStatus(
                    "UNAVAILABLE",
                    ollamaProperties.baseUrl(),
                    ollamaProperties.model(),
                    false,
                    List.of(),
                    "Ollama not reachable at " + ollamaProperties.baseUrl()
            );
        }
    }

    private List<String> extractModelNames(String body) {
        List<String> names = new ArrayList<>();
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode modelsNode = root.path("models");
            if (modelsNode.isArray()) {
                for (JsonNode modelNode : modelsNode) {
                    String name = modelNode.path("name").asText("");
                    if (!name.isBlank()) {
                        names.add(name);
                    }
                }
            }
        } catch (Exception ignored) {
            // Keep empty model list if response payload differs
        }
        return names;
    }
}
