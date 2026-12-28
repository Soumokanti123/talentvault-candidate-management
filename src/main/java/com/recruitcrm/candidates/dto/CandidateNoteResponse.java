package com.recruitcrm.candidates.dto;

import java.time.Instant;
import java.util.UUID;

public record CandidateNoteResponse(
        UUID id,
        UUID candidateId,
        String author,
        String content,
        Instant createdAt
) {
}
