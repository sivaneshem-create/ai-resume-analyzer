package com.resumeanalyzer.dashboard;

import com.resumeanalyzer.entity.ResumeAnalysis;
import com.resumeanalyzer.repository.ResumeAnalysisRepository;
import com.resumeanalyzer.repository.ResumeRepository;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final ResumeRepository resumeRepository;
    private final ResumeAnalysisRepository resumeAnalysisRepository;

    public DashboardController(
            ResumeRepository resumeRepository,
            ResumeAnalysisRepository resumeAnalysisRepository) {
        this.resumeRepository = resumeRepository;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
    }

    @GetMapping("/summary")
    @Transactional(readOnly = true)
    public ResponseEntity<DashboardSummaryResponse> summary() {
        long totalResumes = resumeRepository.count();
        long totalAnalyses = resumeAnalysisRepository.count();
        List<RecentAnalysisItem> recentAnalyses = resumeAnalysisRepository
                .findTop5ByOrderByAnalyzedAtDesc()
                .stream()
                .map(this::toRecentItem)
                .toList();

        return ResponseEntity.ok(new DashboardSummaryResponse(totalResumes, totalAnalyses, recentAnalyses));
    }

    private RecentAnalysisItem toRecentItem(ResumeAnalysis analysis) {
        String resumeName = analysis.getResume() != null ? analysis.getResume().getFileName() : "Unknown";
        String jobTitle = analysis.getJobDescription() != null ? analysis.getJobDescription().getTitle() : "General Evaluation";
        return new RecentAnalysisItem(
                analysis.getId(),
                resumeName,
                jobTitle,
                analysis.getMatchScore(),
                analysis.getAtsScore(),
                analysis.getStatus(),
                analysis.getAnalyzedAt()
        );
    }

    public record DashboardSummaryResponse(
            long totalResumes,
            long totalAnalyses,
            List<RecentAnalysisItem> recentAnalyses
    ) {}

    public record RecentAnalysisItem(
            Long id,
            String fileName,
            String targetRole,
            Integer matchScore,
            Integer atsScore,
            String status,
            OffsetDateTime analyzedAt
    ) {}
}
