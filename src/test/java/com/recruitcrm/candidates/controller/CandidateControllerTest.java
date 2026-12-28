package com.recruitcrm.candidates.controller;

import com.recruitcrm.candidates.domain.CandidateSource;
import com.recruitcrm.candidates.domain.CandidateStatus;
import com.recruitcrm.candidates.dto.CandidateResponse;
import com.recruitcrm.candidates.exception.GlobalExceptionHandler;
import com.recruitcrm.candidates.exception.ResourceNotFoundException;
import com.recruitcrm.candidates.service.CandidateService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CandidateController.class)
@Import(GlobalExceptionHandler.class)
class CandidateControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CandidateService candidateService;

    @Test
    void createCandidateReturnsFieldErrorsOnInvalidPayload() throws Exception {
        String invalidJson = """
                {
                  "firstName": "",
                  "lastName": "Doe",
                  "email": "not-an-email",
                  "yearsOfExperience": 99,
                  "linkedinUrl": "javascript:alert(1)"
                }
                """;

        mockMvc.perform(post("/api/v1/candidates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.firstName").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.yearsOfExperience").exists())
                .andExpect(jsonPath("$.errors.linkedinUrl").exists())
                .andExpect(header().exists("X-Request-Id"));
    }

    @Test
    void createCandidateRejectsUnknownJsonProperties() throws Exception {
        String payload = """
                {
                  "firstName": "Jane",
                  "lastName": "Doe",
                  "email": "jane@example.com",
                  "unexpectedField": "boom"
                }
                """;

        mockMvc.perform(post("/api/v1/candidates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"))
                .andExpect(jsonPath("$.detail").value(containsString("unexpectedField")));
    }

    @Test
    void getCandidateReturnsProblemDetail404WhenNotFound() throws Exception {
        UUID id = UUID.randomUUID();
        when(candidateService.getCandidateById(id))
                .thenThrow(new ResourceNotFoundException("Candidate", id));

        mockMvc.perform(get("/api/v1/candidates/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getCandidateRejectsMalformedUuid() throws Exception {
        mockMvc.perform(get("/api/v1/candidates/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_PARAMETER"));
    }

    @Test
    void exportCsvNeutralizesFormulaInjection() throws Exception {
        CandidateResponse formulaRow = new CandidateResponse(
                UUID.randomUUID(), "=cmd()", "Smith", "=cmd() Smith", "evil@example.com",
                null, "+SUM(1,2)", "Acme", "Remote", new BigDecimal("3.0"), null, "USD",
                CandidateStatus.NEW, Set.of(CandidateStatus.SCREENING), CandidateSource.OTHER,
                null, null, null, List.of("java"), 0L,
                Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2026-12-01T00:00:00Z")
        );
        when(candidateService.exportCandidates(any(), any(), any())).thenReturn(List.of(formulaRow));

        mockMvc.perform(get("/api/v1/candidates/export"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("candidates.csv")))
                .andExpect(content().string(containsString("'=cmd()")))
                .andExpect(content().string(containsString("'+SUM(1,2)")));
    }
}
