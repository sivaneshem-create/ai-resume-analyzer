package com.resumeanalyzer.analysis;

import com.resumeanalyzer.analysis.AtsScoringService.CategoryScore;
import java.time.OffsetDateTime;
import java.util.List;

public record AnalysisResponse(
        Long id,
        Long resumeId,
        String fileName,
        Long jobDescriptionId,
        String jobTitle,
        String company,
        Integer atsScore,
        Integer matchScore,
        String status,
        String aiStatus,
        String aiNote,
        String modelUsed,
        OffsetDateTime analyzedAt,
        String summary,
        List<CategoryScore> scoreBreakdown,
        List<String> matchedSkills,
        List<String> missingSkills,
        List<String> missingKeywords,
        List<String> strengths,
        List<String> weaknesses,
        String projectsEvaluation,
        String educationEvaluation,
        String experienceEvaluation,
        List<RecommendationDto> recommendations
) {
    public record RecommendationDto(
            Long id,
            String category,
            String priority,
            String title,
            String description
    ) {}
}
