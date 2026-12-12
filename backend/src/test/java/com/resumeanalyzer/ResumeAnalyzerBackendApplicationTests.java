package com.resumeanalyzer;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResumeAnalyzerBackendApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthEndpointReturnsApplicationDatabaseAndOllamaStatus() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.application.status").value("UP"))
                .andExpect(jsonPath("$.application.phase").value("Phase 1"))
                .andExpect(jsonPath("$.database.status").value("UP"))
                .andExpect(jsonPath("$.ollama.status").value("DISABLED"));
    }

    @Test
    void dashboardSummaryEndpointReturnsCounts() throws Exception {
        mockMvc.perform(get("/api/dashboard/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResumes").isNumber())
                .andExpect(jsonPath("$.totalAnalyses").isNumber())
                .andExpect(jsonPath("$.recentAnalyses").isArray());
    }
}
