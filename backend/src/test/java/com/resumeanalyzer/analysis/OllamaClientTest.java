package com.resumeanalyzer.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumeanalyzer.analysis.AtsScoringService.AtsEvaluation;
import com.resumeanalyzer.analysis.OllamaClient.QualitativeResult;
import com.resumeanalyzer.config.OllamaProperties;
import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OllamaClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtsScoringService scoringService = new AtsScoringService();

    @Test
    void parsesValidOllamaJsonResponseEvenWithThinkBlock() throws Exception {
        String innerJson = """
                <think>internal reasoning</think>
                {
                  "summary": "Strong Java and Spring Boot foundation.",
                  "strengths": ["Clear Spring Boot and PostgreSQL experience"],
                  "weaknesses": ["No Kubernetes exposure mentioned"],
                  "projectsEvaluation": "Solid backend project with measurable impact.",
                  "educationEvaluation": "B.Tech CS degree clearly stated.",
                  "experienceEvaluation": "Relevant backend engineering work.",
                  "suggestions": [
                    {
                      "category": "SKILLS",
                      "priority": "HIGH",
                      "title": "Add container orchestration project",
                      "description": "Highlight any Kubernetes or cloud deployment work if applicable."
                    }
                  ]
                }
                """;
        String ollamaBody = objectMapper.writeValueAsString(Map.of("response", innerJson));

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/api/generate", exchange -> {
            byte[] bytes = ollamaBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();

        try {
            String baseUrl = "http://localhost:" + server.getAddress().getPort();
            OllamaClient client = new OllamaClient(
                    new OllamaProperties(true, baseUrl, "qwen3:4b", 2, 5),
                    objectMapper
            );
            AtsEvaluation eval = scoringService.evaluate("Java Spring Boot PostgreSQL", "Java Dev", "Java Kubernetes");

            QualitativeResult result = client.analyze("Java Spring Boot PostgreSQL", "Java Dev", "Java Kubernetes", eval);

            assertEquals("COMPLETED", result.aiStatus());
            assertEquals("Strong Java and Spring Boot foundation.", result.summary());
            assertFalse(result.suggestions().isEmpty());
            assertEquals("HIGH", result.suggestions().get(0).priority());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void fallsBackGracefullyWhenOllamaReturnsInvalidJsonOrIsUnavailable() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/api/generate", exchange -> {
            byte[] bytes = "{\"response\":\"not valid json\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();

        try {
            String baseUrl = "http://localhost:" + server.getAddress().getPort();
            OllamaClient invalidJsonClient = new OllamaClient(
                    new OllamaProperties(true, baseUrl, "qwen3:4b", 2, 5),
                    objectMapper
            );
            AtsEvaluation eval = scoringService.evaluate("Java Spring Boot", null, null);

            QualitativeResult invalidResult = invalidJsonClient.analyze("Java Spring Boot", null, null, eval);
            assertEquals("FALLBACK", invalidResult.aiStatus());
            assertTrue(invalidResult.aiNote().contains("could not be parsed"));
        } finally {
            server.stop(0);
        }

        OllamaClient unreachableClient = new OllamaClient(
                new OllamaProperties(true, "http://localhost:19999", "qwen3:4b", 1, 2),
                objectMapper
        );
        AtsEvaluation eval = scoringService.evaluate("Java Spring Boot", null, null);
        QualitativeResult offlineResult = unreachableClient.analyze("Java Spring Boot", null, null, eval);
        assertEquals("FALLBACK", offlineResult.aiStatus());
        assertFalse(offlineResult.suggestions().isEmpty());
    }

    @Test
    void fallsBackGracefullyWhenOllamaTimesOut() throws Exception {
        HttpServer slowServer = HttpServer.create(new InetSocketAddress(0), 0);
        slowServer.createContext("/api/generate", exchange -> {
            try {
                Thread.sleep(2200);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = "{\"response\":\"{}\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        slowServer.start();

        try {
            String baseUrl = "http://localhost:" + slowServer.getAddress().getPort();
            OllamaClient timeoutClient = new OllamaClient(
                    new OllamaProperties(true, baseUrl, "qwen3:4b", 1, 1),
                    objectMapper
            );
            AtsEvaluation eval = scoringService.evaluate("Java Spring Boot", null, null);

            QualitativeResult result = timeoutClient.analyze("Java Spring Boot", null, null, eval);

            assertEquals("FALLBACK", result.aiStatus());
            assertTrue(result.aiNote().toLowerCase().contains("timed out"));
        } finally {
            slowServer.stop(0);
        }
    }
}
