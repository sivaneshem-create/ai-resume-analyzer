package com.resumeanalyzer.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumeanalyzer.config.OllamaProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class OllamaClient {

    private static final Logger log = LoggerFactory.getLogger(OllamaClient.class);
    private static final int MAX_RESUME_CHARS = 7000;
    private static final int MAX_JD_CHARS = 3000;

    private final OllamaProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public OllamaClient(OllamaProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(2, properties.timeoutSeconds())))
                .build();
    }

    public QualitativeResult analyze(
            String resumeText,
            String jobTitle,
            String jobDescription,
            AtsScoringService.AtsEvaluation atsEvaluation) {
        if (!properties.enabled()) {
            return buildFallback(
                    atsEvaluation,
                    "DISABLED",
                    "Local Ollama integration is disabled; displaying deterministic ATS evaluation."
            );
        }

        String baseUrl = properties.baseUrl().replaceAll("/+$", "");
        String prompt = buildPrompt(resumeText, jobTitle, jobDescription, atsEvaluation);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", properties.model());
        payload.put("prompt", prompt);
        payload.put("stream", false);
        payload.put("think", false);
        payload.put("format", "json");
        payload.put("options", Map.of("temperature", 0.2));

        try {
            String requestBody = objectMapper.writeValueAsString(payload);
            int readTimeout = Math.max(1, properties.generateTimeoutSeconds());

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/generate"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(readTimeout))
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("Ollama returned non-2xx status {}", response.statusCode());
                return buildFallback(
                        atsEvaluation,
                        "FALLBACK",
                        "Local Ollama returned HTTP " + response.statusCode() + "; showing deterministic ATS feedback."
                );
            }

            JsonNode outer = objectMapper.readTree(response.body());
            String modelText = outer.path("response").asText("");
            if (modelText.isBlank()) {
                return buildFallback(
                        atsEvaluation,
                        "FALLBACK",
                        "Local Ollama returned an empty response; showing deterministic ATS feedback."
                );
            }

            QualitativeResult parsed = parseModelJson(modelText, atsEvaluation);
            if (parsed != null) {
                return parsed;
            }
            return buildFallback(
                    atsEvaluation,
                    "FALLBACK",
                    "Ollama response could not be parsed as valid JSON; showing deterministic ATS feedback."
            );
        } catch (HttpTimeoutException ex) {
            log.warn("Ollama request timed out: {}", ex.getMessage());
            return buildFallback(
                    atsEvaluation,
                    "FALLBACK",
                    "Local Ollama timed out; showing deterministic ATS feedback."
            );
        } catch (Exception ex) {
            log.warn("Ollama unavailable during analysis: {}", ex.getMessage());
            return buildFallback(
                    atsEvaluation,
                    "FALLBACK",
                    "Local Ollama unavailable at " + properties.baseUrl() + "; showing deterministic ATS feedback."
            );
        }
    }

    private QualitativeResult parseModelJson(String rawResponse, AtsScoringService.AtsEvaluation atsEvaluation) {
        String cleaned = rawResponse
                .replaceAll("(?s)<think>.*?</think>", "")
                .replaceAll("^```(?:json)?\\s*", "")
                .replaceAll("\\s*```$", "")
                .trim();

        int firstBrace = cleaned.indexOf('{');
        int lastBrace = cleaned.lastIndexOf('}');
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            cleaned = cleaned.substring(firstBrace, lastBrace + 1);
        }

        try {
            JsonNode root = objectMapper.readTree(cleaned);
            String summary = root.path("summary").asText("").trim();
            List<String> strengths = readStringList(root.path("strengths"), 6);
            List<String> weaknesses = readStringList(root.path("weaknesses"), 6);
            String projectsEval = root.path("projectsEvaluation").asText("").trim();
            String educationEval = root.path("educationEvaluation").asText("").trim();
            String experienceEval = root.path("experienceEvaluation").asText("").trim();
            List<SuggestionItem> suggestions = readSuggestions(root.path("suggestions"));

            if (summary.isBlank() && strengths.isEmpty() && suggestions.isEmpty()) {
                return null;
            }

            return new QualitativeResult(
                    summary.isBlank() ? buildFallbackSummary(atsEvaluation) : summary,
                    strengths.isEmpty() ? List.of("Resume structure and verified skills detected.") : strengths,
                    weaknesses.isEmpty() ? buildFallbackWeaknesses(atsEvaluation) : weaknesses,
                    projectsEval.isBlank() ? "No additional project critique returned." : projectsEval,
                    educationEval.isBlank() ? "No additional education critique returned." : educationEval,
                    experienceEval.isBlank() ? "No additional experience critique returned." : experienceEval,
                    suggestions.isEmpty() ? buildFallbackSuggestions(atsEvaluation) : suggestions,
                    "COMPLETED",
                    "Analyzed locally using Ollama (" + properties.model() + ")"
            );
        } catch (Exception ex) {
            log.warn("Invalid JSON from Ollama: {}", ex.getMessage());
            return null;
        }
    }

    private List<String> readStringList(JsonNode node, int limit) {
        List<String> items = new ArrayList<>();
        if (node != null && node.isArray()) {
            for (JsonNode child : node) {
                String value = child.asText("").trim();
                if (!value.isBlank() && items.size() < limit) {
                    items.add(value);
                }
            }
        }
        return items;
    }

    private List<SuggestionItem> readSuggestions(JsonNode node) {
        List<SuggestionItem> items = new ArrayList<>();
        if (node != null && node.isArray()) {
            for (JsonNode child : node) {
                String title = child.path("title").asText("").trim();
                String description = child.path("description").asText("").trim();
                if (!title.isBlank() && !description.isBlank() && items.size() < 6) {
                    String category = child.path("category").asText("GENERAL").trim().toUpperCase();
                    if (category.length() > 80) category = category.substring(0, 80);
                    String priority = child.path("priority").asText("MEDIUM").trim().toUpperCase();
                    if (!List.of("HIGH", "MEDIUM", "LOW").contains(priority)) {
                        priority = "MEDIUM";
                    }
                    items.add(new SuggestionItem(category, priority, title, description));
                }
            }
        }
        return items;
    }

    private String buildPrompt(
            String resumeText,
            String jobTitle,
            String jobDescription,
            AtsScoringService.AtsEvaluation atsEvaluation) {
        String truncatedResume = truncate(resumeText, MAX_RESUME_CHARS);
        String truncatedJd = jobDescription != null ? truncate(jobDescription, MAX_JD_CHARS) : "";

        StringBuilder sb = new StringBuilder();
        sb.append("You are a strict, honest technical resume reviewer. Analyze ONLY facts explicitly stated in the resume text below. ");
        sb.append("NEVER invent skills, projects, degrees, or work experience not present in the resume.\n\n");
        sb.append("Deterministic ATS Score: ").append(atsEvaluation.atsScore()).append("/100\n");
        sb.append("Verified Skills Found: ").append(atsEvaluation.matchedSkills()).append("\n");
        if (!atsEvaluation.missingSkills().isEmpty()) {
            sb.append("Missing Target Skills: ").append(atsEvaluation.missingSkills()).append("\n");
        }
        if (jobTitle != null && !jobTitle.isBlank()) {
            sb.append("Target Role: ").append(jobTitle.trim()).append("\n");
        }
        if (!truncatedJd.isBlank()) {
            sb.append("Job Description:\n").append(truncatedJd).append("\n\n");
        }
        sb.append("Resume Text:\n").append(truncatedResume).append("\n\n");
        sb.append("Respond ONLY with valid JSON matching this exact schema:\n");
        sb.append("""
                {
                  "summary": "2-3 sentence grounded assessment",
                  "strengths": ["strength 1", "strength 2"],
                  "weaknesses": ["weakness 1", "weakness 2"],
                  "projectsEvaluation": "concise evaluation of projects mentioned or note if none found",
                  "educationEvaluation": "concise evaluation of education mentioned or note if none found",
                  "experienceEvaluation": "concise evaluation of experience mentioned or note if none found",
                  "suggestions": [
                    {
                      "category": "SKILLS|PROJECTS|EXPERIENCE|FORMATTING|CONTENT",
                      "priority": "HIGH|MEDIUM|LOW",
                      "title": "short actionable title",
                      "description": "specific improvement based only on resume gaps"
                    }
                  ]
                }
                """);
        return sb.toString();
    }

    private QualitativeResult buildFallback(
            AtsScoringService.AtsEvaluation atsEvaluation,
            String aiStatus,
            String aiNote) {
        return new QualitativeResult(
                buildFallbackSummary(atsEvaluation),
                buildFallbackStrengths(atsEvaluation),
                buildFallbackWeaknesses(atsEvaluation),
                findBreakdownExplanation(atsEvaluation, "projectQuality"),
                findBreakdownExplanation(atsEvaluation, "experienceAndEducation"),
                findBreakdownExplanation(atsEvaluation, "contentQuality"),
                buildFallbackSuggestions(atsEvaluation),
                aiStatus,
                aiNote
        );
    }

    private String buildFallbackSummary(AtsScoringService.AtsEvaluation atsEvaluation) {
        return String.format(
                "Deterministic ATS score is %d/100 with %d verified skills detected%s.",
                atsEvaluation.atsScore(),
                atsEvaluation.matchedSkills().size(),
                atsEvaluation.missingSkills().isEmpty()
                        ? ""
                        : " and " + atsEvaluation.missingSkills().size() + " missing target skills"
        );
    }

    private List<String> buildFallbackStrengths(AtsScoringService.AtsEvaluation atsEvaluation) {
        List<String> strengths = new ArrayList<>();
        if (!atsEvaluation.matchedSkills().isEmpty()) {
            strengths.add("Verified technical skills found: " + String.join(", ", atsEvaluation.matchedSkills().stream().limit(8).toList()));
        }
        for (AtsScoringService.CategoryScore item : atsEvaluation.breakdown()) {
            if (item.score() >= Math.ceil(item.maxScore() * 0.7)) {
                strengths.add(item.label() + " scored " + item.score() + "/" + item.maxScore() + ".");
            }
        }
        if (strengths.isEmpty()) {
            strengths.add("Resume text was successfully extracted and evaluated against ATS structure checks.");
        }
        return strengths;
    }

    private List<String> buildFallbackWeaknesses(AtsScoringService.AtsEvaluation atsEvaluation) {
        List<String> weaknesses = new ArrayList<>();
        if (!atsEvaluation.missingSkills().isEmpty()) {
            weaknesses.add("Missing skills from job description: " + String.join(", ", atsEvaluation.missingSkills()));
        }
        for (AtsScoringService.CategoryScore item : atsEvaluation.breakdown()) {
            if (item.score() < Math.ceil(item.maxScore() * 0.5)) {
                weaknesses.add(item.label() + " scored " + item.score() + "/" + item.maxScore() + " — " + item.explanation());
            }
        }
        if (weaknesses.isEmpty()) {
            weaknesses.add("No major structural gaps detected by deterministic checks.");
        }
        return weaknesses;
    }

    private List<SuggestionItem> buildFallbackSuggestions(AtsScoringService.AtsEvaluation atsEvaluation) {
        List<SuggestionItem> suggestions = new ArrayList<>();
        if (!atsEvaluation.missingSkills().isEmpty()) {
            suggestions.add(new SuggestionItem(
                    "SKILLS",
                    "HIGH",
                    "Address missing target skills",
                    "Consider highlighting experience or projects involving: " + String.join(", ", atsEvaluation.missingSkills())
            ));
        }
        for (AtsScoringService.CategoryScore item : atsEvaluation.breakdown()) {
            if (item.score() < item.maxScore() * 0.6) {
                suggestions.add(new SuggestionItem(
                        "ATS",
                        "MEDIUM",
                        "Strengthen " + item.label(),
                        item.explanation()
                ));
            }
        }
        if (suggestions.isEmpty()) {
            suggestions.add(new SuggestionItem(
                    "CONTENT",
                    "LOW",
                    "Tailor bullet points per role",
                    "Keep quantifying project and work outcomes with clear metrics for each target job."
            ));
        }
        return suggestions;
    }

    private String findBreakdownExplanation(AtsScoringService.AtsEvaluation atsEvaluation, String key) {
        return atsEvaluation.breakdown().stream()
                .filter(c -> c.key().equals(key))
                .map(AtsScoringService.CategoryScore::explanation)
                .findFirst()
                .orElse("Evaluated via deterministic ATS rules.");
    }

    private String truncate(String text, int maxChars) {
        if (text == null) return "";
        return text.length() <= maxChars ? text : text.substring(0, maxChars) + "\n...[truncated]";
    }

    public record SuggestionItem(
            String category,
            String priority,
            String title,
            String description
    ) {}

    public record QualitativeResult(
            String summary,
            List<String> strengths,
            List<String> weaknesses,
            String projectsEvaluation,
            String educationEvaluation,
            String experienceEvaluation,
            List<SuggestionItem> suggestions,
            String aiStatus,
            String aiNote
    ) {}
}
