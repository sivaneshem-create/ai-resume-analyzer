package com.resumeanalyzer.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.resumeanalyzer.analysis.AtsScoringService.AtsEvaluation;
import com.resumeanalyzer.analysis.AtsScoringService.CategoryScore;
import org.junit.jupiter.api.Test;

class AtsScoringServiceTest {

    private final AtsScoringService scoringService = new AtsScoringService();

    @Test
    void weightsSumTo100AndMatchOnlyVerifiedSkills() {
        String resume = """
                Jane Doe
                jane@example.com | +1 555-123-4567 | github.com/janedoe
                Summary: Java Backend Developer with 3 years of experience.
                Skills: Java, Spring Boot, PostgreSQL, Docker, REST API, Maven
                Projects:
                - Built an Order Service with Spring Boot and PostgreSQL deployed on Docker, improving latency by 35%.
                - Implemented REST API endpoints and JUnit tests with 90% coverage.
                Experience:
                Software Engineer (2022 - 2025): Designed microservices and reduced query latency by 40%.
                Education:
                B.Tech in Computer Science (2018 - 2022)
                """;
        String jd = "Looking for a Senior Java Developer skilled in Java, Spring Boot, PostgreSQL, Kubernetes, and Kafka.";

        AtsEvaluation evaluation = scoringService.evaluate(resume, "Senior Java Developer", jd);

        int maxSum = evaluation.breakdown().stream().mapToInt(CategoryScore::maxScore).sum();
        int scoreSum = evaluation.breakdown().stream().mapToInt(CategoryScore::score).sum();

        assertEquals(100, maxSum);
        assertEquals(scoreSum, evaluation.atsScore());
        assertTrue(evaluation.atsScore() > 60 && evaluation.atsScore() <= 100);
        assertTrue(evaluation.matchedSkills().containsAll(java.util.List.of("Java", "Spring Boot", "PostgreSQL")));
        assertTrue(evaluation.missingSkills().containsAll(java.util.List.of("Kubernetes", "Kafka")));
        assertFalse(evaluation.matchedSkills().contains("Kubernetes"));
    }

    @Test
    void evaluatesResumeWithoutJobDescriptionWithoutInventingMissingSkills() {
        String resume = "Alice\nalice@dev.io\nSkills: Python, SQL, Git\nProjects: Built analytics dashboard.";

        AtsEvaluation evaluation = scoringService.evaluate(resume, null, null);

        assertTrue(evaluation.atsScore() >= 0 && evaluation.atsScore() <= 100);
        assertTrue(evaluation.matchedSkills().contains("Python"));
        assertTrue(evaluation.missingSkills().isEmpty());
        assertTrue(evaluation.missingKeywords().isEmpty());
        assertEquals(6, evaluation.breakdown().size());
    }
}
