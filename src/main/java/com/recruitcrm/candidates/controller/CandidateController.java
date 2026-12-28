package com.recruitcrm.candidates.controller;

import com.recruitcrm.candidates.domain.CandidateSource;
import com.recruitcrm.candidates.domain.CandidateStatus;
import com.recruitcrm.candidates.dto.CandidateNoteResponse;
import com.recruitcrm.candidates.dto.CandidateResponse;
import com.recruitcrm.candidates.dto.CandidateStatsResponse;
import com.recruitcrm.candidates.dto.CreateCandidateRequest;
import com.recruitcrm.candidates.dto.CreateNoteRequest;
import com.recruitcrm.candidates.dto.PagedResponse;
import com.recruitcrm.candidates.dto.UpdateCandidateRequest;
import com.recruitcrm.candidates.dto.UpdateStatusRequest;
import com.recruitcrm.candidates.repository.CandidateSpecifications;
import com.recruitcrm.candidates.service.CandidateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/candidates")
@Tag(name = "Candidates", description = "CRUD, search, multi-criteria filtering, notes, and pipeline analytics")
public class CandidateController {

    private final CandidateService candidateService;

    public CandidateController(CandidateService candidateService) {
        this.candidateService = candidateService;
    }

    @PostMapping
    @Operation(summary = "Create a new candidate")
    public ResponseEntity<CandidateResponse> createCandidate(@Valid @RequestBody CreateCandidateRequest request) {
        CandidateResponse created = candidateService.createCandidate(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Search and filter candidates with pagination and sorting")
    public PagedResponse<CandidateResponse> searchCandidates(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Set<CandidateStatus> status,
            @RequestParam(required = false) Set<CandidateSource> source,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) List<String> skills,
            @RequestParam(defaultValue = "ALL") String skillMatch,
            @RequestParam(required = false) BigDecimal minExperience,
            @RequestParam(required = false) BigDecimal maxExperience,
            @RequestParam(required = false) BigDecimal minExpectedSalary,
            @RequestParam(required = false) BigDecimal maxExpectedSalary,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdAfter,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdBefore,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(required = false) Integer size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {
        CandidateSpecifications.SearchCriteria criteria = new CandidateSpecifications.SearchCriteria(
                q, status, source, location, skills,
                CandidateService.parseSkillMatch(skillMatch),
                minExperience, maxExperience,
                minExpectedSalary, maxExpectedSalary,
                createdAfter, createdBefore
        );
        return candidateService.searchCandidates(criteria, page, size, sortBy, sortDir);
    }

    @GetMapping("/stats")
    @Operation(summary = "Get aggregate pipeline statistics")
    public CandidateStatsResponse getStats() {
        return candidateService.getStats();
    }

    @GetMapping("/skills")
    @Operation(summary = "List all known skills sorted alphabetically")
    public List<String> listSkills() {
        return candidateService.listAllSkills();
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @Operation(summary = "Export filtered candidates as CSV (max 1000 rows)")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Set<CandidateStatus> status,
            @RequestParam(required = false) Set<CandidateSource> source,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) List<String> skills,
            @RequestParam(defaultValue = "ALL") String skillMatch,
            @RequestParam(required = false) BigDecimal minExperience,
            @RequestParam(required = false) BigDecimal maxExperience,
            @RequestParam(required = false) BigDecimal minExpectedSalary,
            @RequestParam(required = false) BigDecimal maxExpectedSalary,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdAfter,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdBefore,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {
        CandidateSpecifications.SearchCriteria criteria = new CandidateSpecifications.SearchCriteria(
                q, status, source, location, skills,
                CandidateService.parseSkillMatch(skillMatch),
                minExperience, maxExperience,
                minExpectedSalary, maxExpectedSalary,
                createdAfter, createdBefore
        );
        List<CandidateResponse> rows = candidateService.exportCandidates(criteria, sortBy, sortDir);
        String csv = buildCsv(rows);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"candidates.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/{id}")
    @Operation(summary = "View a single candidate by ID")
    public CandidateResponse getCandidate(@PathVariable UUID id) {
        return candidateService.getCandidateById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update candidate information")
    public CandidateResponse updateCandidate(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateCandidateRequest request
    ) {
        return candidateService.updateCandidate(id, request);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Transition a candidate's pipeline status")
    public CandidateResponse updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateStatusRequest request
    ) {
        return candidateService.updateStatus(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft-delete a candidate")
    public ResponseEntity<Void> deleteCandidate(@PathVariable UUID id) {
        candidateService.deleteCandidate(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/notes")
    @Operation(summary = "List recruiter notes for a candidate")
    public List<CandidateNoteResponse> listNotes(@PathVariable UUID id) {
        return candidateService.listNotes(id);
    }

    @PostMapping("/{id}/notes")
    @Operation(summary = "Add a recruiter note to a candidate")
    public ResponseEntity<CandidateNoteResponse> addNote(
            @PathVariable UUID id,
            @Valid @RequestBody CreateNoteRequest request
    ) {
        CandidateNoteResponse note = candidateService.addNote(id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(note);
    }

    private static String buildCsv(List<CandidateResponse> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append("id,first_name,last_name,email,phone,current_title,current_company,location,")
                .append("years_of_experience,expected_salary,currency,status,source,skills,created_at\n");
        for (CandidateResponse c : rows) {
            sb.append(csvCell(c.id())).append(',')
                    .append(csvCell(c.firstName())).append(',')
                    .append(csvCell(c.lastName())).append(',')
                    .append(csvCell(c.email())).append(',')
                    .append(csvCell(c.phone())).append(',')
                    .append(csvCell(c.currentTitle())).append(',')
                    .append(csvCell(c.currentCompany())).append(',')
                    .append(csvCell(c.location())).append(',')
                    .append(csvCell(c.yearsOfExperience())).append(',')
                    .append(csvCell(c.expectedSalary())).append(',')
                    .append(csvCell(c.currency())).append(',')
                    .append(csvCell(c.status())).append(',')
                    .append(csvCell(c.source())).append(',')
                    .append(csvCell(String.join("; ", c.skills()))).append(',')
                    .append(csvCell(c.createdAt()))
                    .append('\n');
        }
        return sb.toString();
    }

    /**
     * Escapes quotes/commas and neutralizes CSV formula injection (=, +, -, @).
     */
    private static String csvCell(Object raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.toString();
        if (!value.isEmpty()) {
            char first = value.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                value = "'" + value;
            }
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
