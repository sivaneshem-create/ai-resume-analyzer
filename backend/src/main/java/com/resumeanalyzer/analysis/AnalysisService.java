package com.resumeanalyzer.analysis;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumeanalyzer.analysis.AnalysisResponse.RecommendationDto;
import com.resumeanalyzer.analysis.AtsScoringService.AtsEvaluation;
import com.resumeanalyzer.analysis.AtsScoringService.CategoryScore;
import com.resumeanalyzer.analysis.OllamaClient.QualitativeResult;
import com.resumeanalyzer.analysis.OllamaClient.SuggestionItem;
import com.resumeanalyzer.config.OllamaProperties;
import com.resumeanalyzer.entity.JobDescription;
import com.resumeanalyzer.entity.Recommendation;
import com.resumeanalyzer.entity.Resume;
import com.resumeanalyzer.entity.ResumeAnalysis;
import com.resumeanalyzer.exception.DuplicateAnalysisException;
import com.resumeanalyzer.exception.ResourceNotFoundException;
import com.resumeanalyzer.repository.JobDescriptionRepository;
import com.resumeanalyzer.repository.RecommendationRepository;
import com.resumeanalyzer.repository.ResumeAnalysisRepository;
import com.resumeanalyzer.repository.ResumeRepository;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalysisService {

    private final Set<String> inFlightAnalyses = ConcurrentHashMap.newKeySet();

    private final ResumeRepository resumeRepository;
    private final JobDescriptionRepository jobDescriptionRepository;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final RecommendationRepository recommendationRepository;
    private final AtsScoringService atsScoringService;
    private final OllamaClient ollamaClient;
    private final OllamaProperties ollamaProperties;
    private final ObjectMapper objectMapper;

    public AnalysisService(
            ResumeRepository resumeRepository,
            JobDescriptionRepository jobDescriptionRepository,
            ResumeAnalysisRepository resumeAnalysisRepository,
            RecommendationRepository recommendationRepository,
            AtsScoringService atsScoringService,
            OllamaClient ollamaClient,
            OllamaProperties ollamaProperties,
            ObjectMapper objectMapper) {
        this.resumeRepository = resumeRepository;
        this.jobDescriptionRepository = jobDescriptionRepository;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.recommendationRepository = recommendationRepository;
        this.atsScoringService = atsScoringService;
        this.ollamaClient = ollamaClient;
        this.ollamaProperties = ollamaProperties;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AnalysisResponse analyzeResume(AnalyzeResumeRequest request) {
        Resume resume = resumeRepository.findById(request.resumeId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with id: " + request.resumeId()));

        String resumeText = resume.getExtractedText();
        if (resumeText == null || resumeText.isBlank()) {
            throw new IllegalArgumentException("Resume #" + resume.getId() + " has no extracted text to analyze.");
        }

        String jobTitle = trimOrNull(request.jobTitle());
        String company = trimOrNull(request.company());
        String jdText = trimOrNull(request.jobDescription());
        String requestKey = buildRequestKey(resume.getId(), jobTitle, company, jdText);

        if (!inFlightAnalyses.add(requestKey)) {
            throw new DuplicateAnalysisException("An identical analysis for this resume is already in progress.");
        }

        try {
            JobDescription savedJob = null;
            if (jdText != null || jobTitle != null) {
                JobDescription job = new JobDescription();
                job.setTitle(jobTitle != null ? jobTitle : "Target Role");
                job.setCompany(company);
                job.setDescriptionText(jdText != null ? jdText : job.getTitle());
                savedJob = jobDescriptionRepository.save(job);
            }

            AtsEvaluation ats = atsScoringService.evaluate(resumeText, jobTitle, jdText);
            QualitativeResult qualitative = ollamaClient.analyze(resumeText, jobTitle, jdText, ats);

            ResumeAnalysis analysis = new ResumeAnalysis();
            analysis.setResume(resume);
            analysis.setJobDescription(savedJob);
            analysis.setAtsScore(ats.atsScore());
            analysis.setMatchScore(ats.matchScore());
            analysis.setSummary(qualitative.summary());
            analysis.setMatchedSkills(writeJson(ats.matchedSkills()));
            analysis.setMissingSkills(writeJson(ats.missingSkills()));
            analysis.setMissingKeywords(writeJson(ats.missingKeywords()));
            analysis.setStrengths(writeJson(qualitative.strengths()));
            analysis.setWeaknesses(writeJson(qualitative.weaknesses()));
            analysis.setProjectsEvaluation(qualitative.projectsEvaluation());
            analysis.setEducationEvaluation(qualitative.educationEvaluation());
            analysis.setExperienceEvaluation(qualitative.experienceEvaluation());
            analysis.setScoreBreakdownJson(writeJson(ats.breakdown()));
            analysis.setStatus("COMPLETED");
            analysis.setAiStatus(qualitative.aiStatus());
            analysis.setAiNote(qualitative.aiNote());
            analysis.setModelUsed("COMPLETED".equals(qualitative.aiStatus()) ? ollamaProperties.model() : "deterministic-ats");

            ResumeAnalysis savedAnalysis = resumeAnalysisRepository.save(analysis);

            List<Recommendation> savedRecommendations = saveRecommendations(savedAnalysis, qualitative.suggestions());
            return toResponse(savedAnalysis, savedRecommendations);
        } finally {
            inFlightAnalyses.remove(requestKey);
        }
    }

    private String buildRequestKey(Long resumeId, String jobTitle, String company, String jdText) {
        int jdHash = jdText != null ? jdText.hashCode() : 0;
        return resumeId + "|" + (jobTitle != null ? jobTitle : "") + "|" + (company != null ? company : "") + "|" + jdHash;
    }

    @Transactional(readOnly = true)
    public List<AnalysisResponse> getAllAnalyses() {
        return resumeAnalysisRepository.findAllByOrderByAnalyzedAtDesc()
                .stream()
                .map(analysis -> toResponse(
                        analysis,
                        recommendationRepository.findByAnalysisIdOrderByIdAsc(analysis.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public AnalysisResponse getAnalysisById(Long id) {
        ResumeAnalysis analysis = resumeAnalysisRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Analysis not found with id: " + id));
        List<Recommendation> recommendations = recommendationRepository.findByAnalysisIdOrderByIdAsc(id);
        return toResponse(analysis, recommendations);
    }

    private List<Recommendation> saveRecommendations(ResumeAnalysis analysis, List<SuggestionItem> suggestions) {
        List<Recommendation> entities = suggestions.stream().map(item -> {
            Recommendation rec = new Recommendation();
            rec.setAnalysis(analysis);
            rec.setCategory(item.category());
            rec.setPriority(item.priority());
            rec.setTitle(item.title().length() > 255 ? item.title().substring(0, 255) : item.title());
            rec.setDescription(item.description());
            return rec;
        }).toList();
        return recommendationRepository.saveAll(entities);
    }

    private AnalysisResponse toResponse(ResumeAnalysis analysis, List<Recommendation> recommendations) {
        Resume resume = analysis.getResume();
        JobDescription job = analysis.getJobDescription();

        List<RecommendationDto> recDtos = recommendations.stream()
                .map(r -> new RecommendationDto(r.getId(), r.getCategory(), r.getPriority(), r.getTitle(), r.getDescription()))
                .toList();

        return new AnalysisResponse(
                analysis.getId(),
                resume != null ? resume.getId() : null,
                resume != null ? resume.getFileName() : "Unknown",
                job != null ? job.getId() : null,
                job != null ? job.getTitle() : "General Evaluation",
                job != null ? job.getCompany() : null,
                analysis.getAtsScore(),
                analysis.getMatchScore(),
                analysis.getStatus(),
                analysis.getAiStatus(),
                analysis.getAiNote(),
                analysis.getModelUsed(),
                analysis.getAnalyzedAt(),
                analysis.getSummary(),
                readJson(analysis.getScoreBreakdownJson(), new TypeReference<>() {}, List.of()),
                readJson(analysis.getMatchedSkills(), new TypeReference<>() {}, List.of()),
                readJson(analysis.getMissingSkills(), new TypeReference<>() {}, List.of()),
                readJson(analysis.getMissingKeywords(), new TypeReference<>() {}, List.of()),
                readJson(analysis.getStrengths(), new TypeReference<>() {}, List.of()),
                readJson(analysis.getWeaknesses(), new TypeReference<>() {}, List.of()),
                analysis.getProjectsEvaluation(),
                analysis.getEducationEvaluation(),
                analysis.getExperienceEvaluation(),
                recDtos
        );
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize analysis field", ex);
        }
    }

    private <T> T readJson(String raw, TypeReference<T> typeRef, T fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return objectMapper.readValue(raw, typeRef);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
