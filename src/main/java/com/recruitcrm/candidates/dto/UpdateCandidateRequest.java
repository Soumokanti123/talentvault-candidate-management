package com.recruitcrm.candidates.dto;

import com.recruitcrm.candidates.domain.CandidateSource;
import com.recruitcrm.candidates.domain.CandidateStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record UpdateCandidateRequest(
        @NotBlank(message = "First name is required")
        @Size(max = 100, message = "First name must be at most 100 characters")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(max = 100, message = "Last name must be at most 100 characters")
        String lastName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid email address")
        @Size(max = 255, message = "Email must be at most 255 characters")
        String email,

        @Pattern(regexp = "^$|^[+0-9()\\-\\s]{6,32}$", message = "Phone must contain 6 to 32 valid phone characters")
        String phone,

        @Size(max = 150, message = "Current title must be at most 150 characters")
        String currentTitle,

        @Size(max = 150, message = "Current company must be at most 150 characters")
        String currentCompany,

        @Size(max = 150, message = "Location must be at most 150 characters")
        String location,

        @DecimalMin(value = "0.0", message = "Years of experience cannot be negative")
        @DecimalMax(value = "60.0", message = "Years of experience cannot exceed 60")
        @Digits(integer = 2, fraction = 1, message = "Years of experience supports at most 1 decimal place")
        BigDecimal yearsOfExperience,

        @DecimalMin(value = "0.0", message = "Expected salary cannot be negative")
        @Digits(integer = 10, fraction = 2, message = "Expected salary supports at most 2 decimal places")
        BigDecimal expectedSalary,

        @Pattern(regexp = "^$|^[A-Za-z]{3}$", message = "Currency must be a 3-letter ISO code (e.g. USD)")
        String currency,

        CandidateStatus status,

        CandidateSource source,

        @Pattern(regexp = "^$|^https?://\\S+$", message = "LinkedIn URL must start with http:// or https://")
        @Size(max = 500, message = "LinkedIn URL must be at most 500 characters")
        String linkedinUrl,

        @Pattern(regexp = "^$|^https?://\\S+$", message = "Resume URL must start with http:// or https://")
        @Size(max = 500, message = "Resume URL must be at most 500 characters")
        String resumeUrl,

        @Size(max = 4000, message = "Summary must be at most 4000 characters")
        String summary,

        @Size(max = 30, message = "A candidate can have at most 30 skills")
        List<@NotBlank(message = "Skill name cannot be blank") @Size(max = 80, message = "Skill name must be at most 80 characters") String> skills,

        /**
         * Optional optimistic-locking version returned on GET. When provided and stale, returns 409 Conflict.
         */
        Long version
) {
}
