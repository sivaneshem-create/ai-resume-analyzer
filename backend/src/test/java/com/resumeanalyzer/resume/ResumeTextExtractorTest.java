package com.resumeanalyzer.resume;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.junit.jupiter.api.Test;

class ResumeTextExtractorTest {

    private final ResumeTextExtractor extractor = new ResumeTextExtractor();

    @Test
    void extractsTextFromValidPdf() throws Exception {
        byte[] pdfBytes = createSamplePdf("Jane Doe - Senior Java Developer");

        String extracted = extractor.extractText(pdfBytes, "PDF");

        assertTrue(extracted.contains("Jane Doe - Senior Java Developer"));
    }

    @Test
    void extractsTextFromValidDocx() throws Exception {
        byte[] docxBytes = createSampleDocx("John Smith - Spring Boot & PostgreSQL");

        String extracted = extractor.extractText(docxBytes, "DOCX");

        assertTrue(extracted.contains("John Smith - Spring Boot & PostgreSQL"));
    }

    @Test
    void rejectsEmptyOrCorruptContent() {
        assertThrows(IllegalArgumentException.class, () -> extractor.extractText(new byte[0], "PDF"));
        assertThrows(IllegalArgumentException.class, () -> extractor.extractText("not-a-pdf".getBytes(), "PDF"));
        assertThrows(IllegalArgumentException.class, () -> extractor.extractText("not-a-docx".getBytes(), "DOCX"));
        assertEquals(
                "Unsupported resume format: TXT",
                assertThrows(IllegalArgumentException.class, () -> extractor.extractText("abc".getBytes(), "TXT"))
                        .getMessage()
        );
    }

    static byte[] createSamplePdf(String text) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(doc, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(50, 700);
                stream.showText(text);
                stream.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    static byte[] createSampleDocx(String text) throws Exception {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph paragraph = doc.createParagraph();
            XWPFRun run = paragraph.createRun();
            run.setText(text);
            doc.write(out);
            return out.toByteArray();
        }
    }
}
