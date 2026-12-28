package com.recruitcrm.candidates;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.test.context.TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:candidates_e2e_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
})
class CandidateIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullCandidateLifecycleWorksEndToEnd() throws Exception {
        String email = "e2e.candidate@example.com";
        String createPayload = """
                {
                  "firstName": "Neha",
                  "lastName": "Kapoor",
                  "email": "%s",
                  "phone": "+91-9988776655",
                  "currentTitle": "Senior Java Engineer",
                  "currentCompany": "TechNova",
                  "location": "Bengaluru, India",
                  "yearsOfExperience": 6.0,
                  "expectedSalary": 55000,
                  "currency": "USD",
                  "status": "NEW",
                  "source": "REFERRAL",
                  "linkedinUrl": "https://linkedin.com/in/neha-kapoor",
                  "summary": "Experienced in distributed Spring Boot systems.",
                  "skills": ["Java", "Spring Boot", "AWS", "Kafka"]
                }
                """.formatted(email);

        // 1. Create
        MvcResult createResult = mockMvc.perform(post("/api/v1/candidates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.version").value(0))
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String id = created.get("id").asText();

        // 2. Duplicate email rejected with 409
        mockMvc.perform(post("/api/v1/candidates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_EMAIL"));

        // 3. Search & multi-criteria filter locates the created candidate
        mockMvc.perform(get("/api/v1/candidates")
                        .param("q", "TechNova")
                        .param("status", "NEW")
                        .param("skills", "java", "kafka")
                        .param("skillMatch", "ALL")
                        .param("minExperience", "5")
                        .param("maxExpectedSalary", "60000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id));

        // 4. Invalid status transition rejected with 422
        mockMvc.perform(patch("/api/v1/candidates/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "status": "HIRED", "version": 0 }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("INVALID_STATUS_TRANSITION"));

        // 5. Valid status transition increments version
        mockMvc.perform(patch("/api/v1/candidates/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "status": "SCREENING", "version": 0 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCREENING"))
                .andExpect(jsonPath("$.version").value(1));

        // 6. Stale version update returns 409 Conflict
        String staleUpdate = """
                {
                  "firstName": "Neha",
                  "lastName": "Kapoor",
                  "email": "%s",
                  "yearsOfExperience": 7.0,
                  "status": "SCREENING",
                  "source": "REFERRAL",
                  "skills": ["Java"],
                  "version": 0
                }
                """.formatted(email);

        mockMvc.perform(put("/api/v1/candidates/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(staleUpdate))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CONCURRENT_MODIFICATION"));

        // 7. Current version update succeeds
        String validUpdate = staleUpdate.replace("\"version\": 0", "\"version\": 1");
        mockMvc.perform(put("/api/v1/candidates/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.yearsOfExperience").value(7.0))
                .andExpect(jsonPath("$.version").value(2));

        // 8. Add and list recruiter note
        mockMvc.perform(post("/api/v1/candidates/{id}/notes", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "author": "Interviewer A", "content": "Excellent concurrency fundamentals." }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.author").value("Interviewer A"));

        mockMvc.perform(get("/api/v1/candidates/{id}/notes", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // 9. Stats endpoint responds cleanly
        MvcResult statsResult = mockMvc.perform(get("/api/v1/candidates/stats"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode stats = objectMapper.readTree(statsResult.getResponse().getContentAsString());
        assertThat(stats.get("totalCandidates").asLong()).isGreaterThanOrEqualTo(11);

        // 10. Soft delete hides candidate from GET and frees email for re-creation
        mockMvc.perform(delete("/api/v1/candidates/{id}", id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/candidates/{id}", id))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/candidates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email));
    }
}
