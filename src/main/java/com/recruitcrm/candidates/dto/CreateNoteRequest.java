package com.recruitcrm.candidates.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateNoteRequest(
        @NotBlank(message = "Author is required")
        @Size(max = 120, message = "Author must be at most 120 characters")
        String author,

        @NotBlank(message = "Note content is required")
        @Size(max = 2000, message = "Note content must be at most 2000 characters")
        String content
) {
}
