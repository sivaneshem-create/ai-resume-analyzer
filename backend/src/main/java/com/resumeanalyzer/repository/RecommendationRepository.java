package com.resumeanalyzer.repository;

import com.resumeanalyzer.entity.Recommendation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecommendationRepository extends JpaRepository<Recommendation, Long> {

    List<Recommendation> findByAnalysisIdOrderByIdAsc(Long analysisId);
}
