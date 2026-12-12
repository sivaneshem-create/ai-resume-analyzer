package com.resumeanalyzer.resume;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;

@Component
public class ResumeTextExtractor {

    public String extractText(byte[] content, String fileType) {
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("Uploaded file is empty");
        }

        String rawText = switch (fileType.toUpperCase()) {
            case "PDF" -> extractFromPdf(content);
            case "DOCX" -> extractFromDocx(content);
            default -> throw new IllegalArgumentException("Unsupported resume format: " + fileType);
        };

        return normalizeText(rawText);
    }

    private String extractFromPdf(byte[] content) {
        try (PDDocument document = Loader.loadPDF(content)) {
            if (document.isEncrypted()) {
                throw new IllegalArgumentException("Encrypted PDF resumes are not supported");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(document);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new IllegalArgumentException("Unable to read PDF document. Please verify the file is valid.");
        }
    }

    private String extractFromDocx(byte[] content) {
        try (ByteArrayInputStream inputStream = new ByteArrayInputStream(content);
             XWPFDocument document = new XWPFDocument(inputStream);
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            return extractor.getText();
        } catch (Exception ex) {
            throw new IllegalArgumentException("Unable to read DOCX document. Please verify the file is valid.");
        }
    }

    private String normalizeText(String text) {
        if (text == null) {
            return "";
        }
        return text
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .replaceAll("\n{3,}", "\n\n")
                .trim();
    }
}
