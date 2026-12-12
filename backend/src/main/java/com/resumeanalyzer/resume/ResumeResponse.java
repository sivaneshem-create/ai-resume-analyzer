package com.resumeanalyzer.resume;

import com.resumeanalyzer.entity.Resume;
import java.time.OffsetDateTime;

public record ResumeResponse(
        Long id,
        String fileName,
        String fileType,
        Long fileSize,
        String extractedText,
        int extractedTextLength,
        OffsetDateTime uploadedAt
) {
    public static ResumeResponse from(Resume resume) {
        String text = resume.getExtractedText() != null ? resume.getExtractedText() : "";
        return new ResumeResponse(
                resume.getId(),
                resume.getFileName(),
                resume.getFileType(),
                resume.getFileSize(),
                text,
                text.length(),
                resume.getUploadedAt()
        );
    }
}
