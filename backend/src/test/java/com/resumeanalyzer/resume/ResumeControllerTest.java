package com.resumeanalyzer.resume;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResumeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void uploadPdfStoresMetadataAndExtractsText() throws Exception {
        byte[] pdfBytes = ResumeTextExtractorTest.createSamplePdf("Alex Rivera - Cloud Architect");
        MockMultipartFile file = new MockMultipartFile(
                "file", "alex-resume.pdf", "application/pdf", pdfBytes);

        MvcResult result = mockMvc.perform(multipart("/api/resumes/upload").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fileName").value("alex-resume.pdf"))
                .andExpect(jsonPath("$.fileType").value("PDF"))
                .andExpect(jsonPath("$.extractedText", containsString("Alex Rivera - Cloud Architect")))
                .andReturn();

        JsonNode created = objectMapper.readTree(result.getResponse().getContentAsString());
        long id = created.get("id").asLong();

        mockMvc.perform(get("/api/resumes/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileName").value("alex-resume.pdf"));

        mockMvc.perform(get("/api/resumes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(1)));
    }

    @Test
    void uploadDocxStoresMetadataAndExtractsText() throws Exception {
        byte[] docxBytes = ResumeTextExtractorTest.createSampleDocx("Priya Nair - Full Stack Engineer");
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "priya-cv.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                docxBytes);

        mockMvc.perform(multipart("/api/resumes/upload").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("priya-cv.docx"))
                .andExpect(jsonPath("$.fileType").value("DOCX"))
                .andExpect(jsonPath("$.extractedText", containsString("Priya Nair - Full Stack Engineer")));
    }

    @Test
    void rejectsUnsupportedEmptyAndOversizedFiles() throws Exception {
        MockMultipartFile txtFile = new MockMultipartFile(
                "file", "notes.txt", "text/plain", "hello".getBytes());
        mockMvc.perform(multipart("/api/resumes/upload").file(txtFile))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Unsupported file type")));

        MockMultipartFile emptyPdf = new MockMultipartFile(
                "file", "empty.pdf", "application/pdf", new byte[0]);
        mockMvc.perform(multipart("/api/resumes/upload").file(emptyPdf))
                .andExpect(status().isBadRequest());

        byte[] oversized = new byte[10 * 1024 * 1024 + 10];
        oversized[0] = '%';
        oversized[1] = 'P';
        oversized[2] = 'D';
        oversized[3] = 'F';
        MockMultipartFile hugePdf = new MockMultipartFile(
                "file", "huge.pdf", "application/pdf", oversized);
        mockMvc.perform(multipart("/api/resumes/upload").file(hugePdf))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("exceeds maximum allowed limit")));
    }

    @Test
    void getMissingResumeReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/resumes/999999"))
                .andExpect(status().isNotFound());
    }
}
