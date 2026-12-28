package com.recruitcrm.candidates.dto;

import com.recruitcrm.candidates.domain.CandidateSource;
import com.recruitcrm.candidates.domain.CandidateStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record CandidateResponse(
        UUID id,
        String firstName,
        String lastName,
        String fullName,
        String email,
        String phone,
        String currentTitle,
        String currentCompany,
        String location,
        BigDecimal yearsOfExperience,
        BigDecimal expectedSalary,
        String currency,
        CandidateStatus status,
        Set<CandidateStatus> allowedNextStatuses,
        CandidateSource source,
        String linkedinUrl,
        String resumeUrl,
        String summary,
        List<String> skills,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
