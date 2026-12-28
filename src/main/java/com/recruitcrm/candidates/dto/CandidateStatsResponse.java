package com.recruitcrm.candidates.dto;

import java.math.BigDecimal;
import java.util.Map;

public record CandidateStatsResponse(
        long totalCandidates,
        BigDecimal averageYearsOfExperience,
        Map<String, Long> countByStatus
) {
}
