package com.resumeanalyzer.resume;

import com.resumeanalyzer.entity.Resume;
import com.resumeanalyzer.exception.ResourceNotFoundException;
import com.resumeanalyzer.repository.ResumeRepository;
import java.io.IOException;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ResumeService {

    private static final Set<String> ALLOWED_PDF_MIME_TYPES = Set.of(
            "application/pdf",
            "application/x-pdf",
            "application/octet-stream"
    );
    private static final Set<String> ALLOWED_DOCX_MIME_TYPES = Set.of(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/zip",
            "application/octet-stream"
    );

    private final ResumeRepository resumeRepository;
    private final ResumeTextExtractor textExtractor;
    private final long maxFileSizeBytes;

    public ResumeService(
            ResumeRepository resumeRepository,
            ResumeTextExtractor textExtractor,
            @Value("${app.upload.max-file-size-bytes:10485760}") long maxFileSizeBytes) {
        this.resumeRepository = resumeRepository;
        this.textExtractor = textExtractor;
        this.maxFileSizeBytes = maxFileSizeBytes;
    }

    @Transactional
    public ResumeResponse uploadResume(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please select a non-empty PDF or DOCX resume file");
        }
        if (file.getSize() > maxFileSizeBytes) {
            throw new IllegalArgumentException(
                    "File size exceeds maximum allowed limit of " + (maxFileSizeBytes / (1024 * 1024)) + " MB");
        }

        String sanitizedFileName = sanitizeFileName(file.getOriginalFilename());
        String fileType = resolveAndValidateFileType(sanitizedFileName, file.getContentType());

        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException ex) {
            throw new IllegalArgumentException("Failed to read uploaded file content");
        }

        validateMagicBytes(content, fileType);
        String extractedText = textExtractor.extractText(content, fileType);

        Resume resume = new Resume();
        resume.setFileName(sanitizedFileName);
        resume.setFileType(fileType);
        resume.setFileSize(file.getSize());
        resume.setExtractedText(extractedText);

        Resume saved = resumeRepository.save(resume);
        return ResumeResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<ResumeResponse> getAllResumes() {
        return resumeRepository.findAllByOrderByUploadedAtDesc()
                .stream()
                .map(ResumeResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ResumeResponse getResumeById(Long id) {
        Resume resume = resumeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with id: " + id));
        return ResumeResponse.from(resume);
    }

    private String sanitizeFileName(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new IllegalArgumentException("File name is required");
        }
        String fileName = Paths.get(originalFilename).getFileName().toString().trim();
        if (fileName.isBlank()) {
            throw new IllegalArgumentException("File name is invalid");
        }
        return fileName.length() > 255 ? fileName.substring(0, 255) : fileName;
    }

    private String resolveAndValidateFileType(String fileName, String contentType) {
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        String normalizedMime = contentType != null ? contentType.toLowerCase(Locale.ROOT).trim() : null;

        if (lowerName.endsWith(".pdf")) {
            if (normalizedMime != null && !normalizedMime.isEmpty() && !ALLOWED_PDF_MIME_TYPES.contains(normalizedMime)) {
                throw new IllegalArgumentException("Invalid MIME type for PDF file: " + contentType);
            }
            return "PDF";
        }

        if (lowerName.endsWith(".docx")) {
            if (normalizedMime != null && !normalizedMime.isEmpty() && !ALLOWED_DOCX_MIME_TYPES.contains(normalizedMime)) {
                throw new IllegalArgumentException("Invalid MIME type for DOCX file: " + contentType);
            }
            return "DOCX";
        }

        throw new IllegalArgumentException("Unsupported file type. Only .pdf and .docx resumes are accepted.");
    }

    private void validateMagicBytes(byte[] content, String fileType) {
        if ("PDF".equals(fileType)) {
            if (content.length < 4
                    || content[0] != '%'
                    || content[1] != 'P'
                    || content[2] != 'D'
                    || content[3] != 'F') {
                throw new IllegalArgumentException("Uploaded file does not have a valid PDF signature");
            }
        } else if ("DOCX".equals(fileType)) {
            if (content.length < 2 || content[0] != 'P' || content[1] != 'K') {
                throw new IllegalArgumentException("Uploaded file does not have a valid DOCX signature");
            }
        }
    }
}
