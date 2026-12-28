package com.recruitcrm.candidates.dto;

import com.recruitcrm.candidates.domain.CandidateStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(
        @NotNull(message = "Status is required")
        CandidateStatus status,
        Long version
) {
}
