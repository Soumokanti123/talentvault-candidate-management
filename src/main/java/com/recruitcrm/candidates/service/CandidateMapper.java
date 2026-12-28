package com.recruitcrm.candidates.service;

import com.recruitcrm.candidates.domain.Candidate;
import com.recruitcrm.candidates.domain.CandidateNote;
import com.recruitcrm.candidates.domain.Skill;
import com.recruitcrm.candidates.dto.CandidateNoteResponse;
import com.recruitcrm.candidates.dto.CandidateResponse;
import com.recruitcrm.candidates.dto.PagedResponse;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CandidateMapper {

    public CandidateResponse toResponse(Candidate candidate) {
        List<String> sortedSkills = candidate.getSkills().stream()
                .map(Skill::getName)
                .sorted()
                .toList();

        return new CandidateResponse(
                candidate.getId(),
                candidate.getFirstName(),
                candidate.getLastName(),
                candidate.getFirstName() + " " + candidate.getLastName(),
                candidate.getEmail(),
                candidate.getPhone(),
                candidate.getCurrentTitle(),
                candidate.getCurrentCompany(),
                candidate.getLocation(),
                candidate.getYearsOfExperience(),
                candidate.getExpectedSalary(),
                candidate.getCurrency(),
                candidate.getStatus(),
                candidate.getStatus().allowedNextStatuses(),
                candidate.getSource(),
                candidate.getLinkedinUrl(),
                candidate.getResumeUrl(),
                candidate.getSummary(),
                sortedSkills,
                candidate.getVersion(),
                candidate.getCreatedAt(),
                candidate.getUpdatedAt()
        );
    }

    public CandidateNoteResponse toNoteResponse(CandidateNote note) {
        return new CandidateNoteResponse(
                note.getId(),
                note.getCandidate().getId(),
                note.getAuthor(),
                note.getContent(),
                note.getCreatedAt()
        );
    }

    public <T> PagedResponse<T> toPagedResponse(Page<T> page) {
        return new PagedResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.hasNext(),
                page.hasPrevious()
        );
    }
}
