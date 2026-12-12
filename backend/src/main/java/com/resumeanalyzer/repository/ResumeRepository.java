package com.resumeanalyzer.repository;

import com.resumeanalyzer.entity.Resume;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeRepository extends JpaRepository<Resume, Long> {

    List<Resume> findAllByOrderByUploadedAtDesc();
}
