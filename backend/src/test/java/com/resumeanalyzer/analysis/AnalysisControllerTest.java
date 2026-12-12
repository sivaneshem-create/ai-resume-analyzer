package com.resumeanalyzer.analysis;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AnalysisControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void analyzeUploadedResumePersistsAndRetrievesFullAnalysis() throws Exception {
        byte[] pdfBytes = createSamplePdf(
                "Sam Lee sam@example.com Skills: Java, Spring Boot, PostgreSQL, Docker Projects: Built API service Education: B.Tech 2022"
        );
        MockMultipartFile file = new MockMultipartFile("file", "sam-resume.pdf", "application/pdf", pdfBytes);

        MvcResult uploadResult = mockMvc.perform(multipart("/api/resumes/upload").file(file))
                .andExpect(status().isCreated())
                .andReturn();
        long resumeId = objectMapper.readTree(uploadResult.getResponse().getContentAsString()).get("id").asLong();

        String requestBody = objectMapper.writeValueAsString(new AnalyzeResumeRequest(
                resumeId,
                "Java Backend Developer",
                "LocalTech",
                "Looking for Java, Spring Boot, PostgreSQL, and Kubernetes experience."
        ));

        MvcResult analysisResult = mockMvc.perform(post("/api/analyses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.resumeId").value(resumeId))
                .andExpect(jsonPath("$.atsScore").isNumber())
                .andExpect(jsonPath("$.scoreBreakdown.length()").value(6))
                .andExpect(jsonPath("$.matchedSkills").isArray())
                .andExpect(jsonPath("$.missingSkills").isArray())
                .andExpect(jsonPath("$.recommendations").isArray())
                .andReturn();

        JsonNode created = objectMapper.readTree(analysisResult.getResponse().getContentAsString());
        long analysisId = created.get("id").asLong();

        mockMvc.perform(get("/api/analyses/{id}", analysisId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileName").value("sam-resume.pdf"))
                .andExpect(jsonPath("$.jobTitle").value("Java Backend Developer"));

        mockMvc.perform(get("/api/analyses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(1)));
    }

    @Test
    void analyzeUploadedDocxWithoutJobDescriptionUpdatesDashboardAndHistory() throws Exception {
        byte[] docxBytes = createSampleDocx(
                "Maya Patel maya@dev.io Skills: Python, SQL, Docker Projects: Built ETL pipeline Education: B.Sc CS 2023"
        );
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "maya-cv.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                docxBytes);

        MvcResult uploadResult = mockMvc.perform(multipart("/api/resumes/upload").file(file))
                .andExpect(status().isCreated())
                .andReturn();
        long resumeId = objectMapper.readTree(uploadResult.getResponse().getContentAsString()).get("id").asLong();

        String requestBody = objectMapper.writeValueAsString(
                new AnalyzeResumeRequest(resumeId, null, null, null));

        mockMvc.perform(post("/api/analyses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("maya-cv.docx"))
                .andExpect(jsonPath("$.jobTitle").value("General Evaluation"))
                .andExpect(jsonPath("$.atsScore").isNumber())
                .andExpect(jsonPath("$.missingSkills").isEmpty());

        mockMvc.perform(get("/api/dashboard/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResumes", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.totalAnalyses", greaterThanOrEqualTo(1)));
    }

    @Test
    void analyzeMissingResumeReturnsNotFound() throws Exception {
        String requestBody = objectMapper.writeValueAsString(
                new AnalyzeResumeRequest(999999L, null, null, null));

        mockMvc.perform(post("/api/analyses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isNotFound());
    }

    private byte[] createSamplePdf(String text) throws Exception {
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

    private byte[] createSampleDocx(String text) throws Exception {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph paragraph = doc.createParagraph();
            XWPFRun run = paragraph.createRun();
            run.setText(text);
            doc.write(out);
            return out.toByteArray();
        }
    }
}
