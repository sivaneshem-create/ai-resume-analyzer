package com.resumeanalyzer.analysis;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumeanalyzer.analysis.OllamaClient.QualitativeResult;
import com.resumeanalyzer.config.OllamaProperties;
import com.resumeanalyzer.entity.Resume;
import com.resumeanalyzer.entity.ResumeAnalysis;
import com.resumeanalyzer.exception.DuplicateAnalysisException;
import com.resumeanalyzer.repository.JobDescriptionRepository;
import com.resumeanalyzer.repository.RecommendationRepository;
import com.resumeanalyzer.repository.ResumeAnalysisRepository;
import com.resumeanalyzer.repository.ResumeRepository;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class AnalysisServiceDuplicateTest {

    @Test
    void rejectsConcurrentIdenticalAnalysisRequests() throws Exception {
        ResumeRepository resumeRepo = mock(ResumeRepository.class);
        JobDescriptionRepository jobRepo = mock(JobDescriptionRepository.class);
        ResumeAnalysisRepository analysisRepo = mock(ResumeAnalysisRepository.class);
        RecommendationRepository recRepo = mock(RecommendationRepository.class);

        Resume resume = new Resume();
        resume.setId(42L);
        resume.setFileName("test.pdf");
        resume.setExtractedText("Java Spring Boot PostgreSQL");
        when(resumeRepo.findById(42L)).thenReturn(Optional.of(resume));

        ResumeAnalysis saved = new ResumeAnalysis();
        saved.setId(1L);
        saved.setResume(resume);
        when(analysisRepo.save(any())).thenReturn(saved);
        when(recRepo.saveAll(any())).thenReturn(List.of());

        CountDownLatch enteredOllama = new CountDownLatch(1);
        CountDownLatch allowProceed = new CountDownLatch(1);

        OllamaClient blockingClient = new OllamaClient(
                new OllamaProperties(false, "http://localhost:11434", "qwen3:4b", 2, 5),
                new ObjectMapper()) {
            @Override
            public QualitativeResult analyze(
                    String resumeText,
                    String jobTitle,
                    String jobDescription,
                    AtsScoringService.AtsEvaluation atsEvaluation) {
                enteredOllama.countDown();
                try {
                    allowProceed.await(3, TimeUnit.SECONDS);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                return super.analyze(resumeText, jobTitle, jobDescription, atsEvaluation);
            }
        };

        AnalysisService service = new AnalysisService(
                resumeRepo,
                jobRepo,
                analysisRepo,
                recRepo,
                new AtsScoringService(),
                blockingClient,
                new OllamaProperties(false, "http://localhost:11434", "qwen3:4b", 2, 5),
                new ObjectMapper()
        );

        AnalyzeResumeRequest request = new AnalyzeResumeRequest(42L, "Java Dev", null, "Java Spring");
        var executor = Executors.newSingleThreadExecutor();
        try {
            Future<?> first = executor.submit(() -> service.analyzeResume(request));
            enteredOllama.await(3, TimeUnit.SECONDS);

            assertThrows(DuplicateAnalysisException.class, () -> service.analyzeResume(request));

            allowProceed.countDown();
            first.get(3, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
    }
}
