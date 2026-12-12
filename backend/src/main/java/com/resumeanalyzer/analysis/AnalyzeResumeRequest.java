package com.resumeanalyzer.analysis;

import jakarta.validation.constraints.NotNull;

public record AnalyzeResumeRequest(
        @NotNull(message = "resumeId is required")
        Long resumeId,
        String jobTitle,
        String company,
        String jobDescription
) {
}
