package com.resumeanalyzer.repository;

import com.resumeanalyzer.entity.ResumeAnalysis;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeAnalysisRepository extends JpaRepository<ResumeAnalysis, Long> {

    List<ResumeAnalysis> findTop5ByOrderByAnalyzedAtDesc();

    List<ResumeAnalysis> findAllByOrderByAnalyzedAtDesc();
}
