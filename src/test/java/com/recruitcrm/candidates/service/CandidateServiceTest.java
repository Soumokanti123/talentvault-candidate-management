package com.recruitcrm.candidates.service;

import com.recruitcrm.candidates.domain.Candidate;
import com.recruitcrm.candidates.domain.CandidateSource;
import com.recruitcrm.candidates.domain.CandidateStatus;
import com.recruitcrm.candidates.domain.Skill;
import com.recruitcrm.candidates.domain.SkillMatchMode;
import com.recruitcrm.candidates.dto.CandidateResponse;
import com.recruitcrm.candidates.dto.CreateCandidateRequest;
import com.recruitcrm.candidates.dto.UpdateCandidateRequest;
import com.recruitcrm.candidates.dto.UpdateStatusRequest;
import com.recruitcrm.candidates.exception.DuplicateEmailException;
import com.recruitcrm.candidates.exception.InvalidFilterException;
import com.recruitcrm.candidates.exception.InvalidStatusTransitionException;
import com.recruitcrm.candidates.exception.OptimisticConflictException;
import com.recruitcrm.candidates.exception.ResourceNotFoundException;
import com.recruitcrm.candidates.repository.CandidateNoteRepository;
import com.recruitcrm.candidates.repository.CandidateRepository;
import com.recruitcrm.candidates.repository.CandidateSpecifications;
import com.recruitcrm.candidates.repository.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidateServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-20T10:00:00Z");

    @Mock
    private CandidateRepository candidateRepository;
    @Mock
    private SkillRepository skillRepository;
    @Mock
    private CandidateNoteRepository noteRepository;

    private CandidateService candidateService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        candidateService = new CandidateService(
                candidateRepository, skillRepository, noteRepository, new CandidateMapper(), fixedClock, 20, 100
        );
    }

    @Test
    void createCandidateNormalizesEmailCurrencyAndSkills() {
        CreateCandidateRequest request = new CreateCandidateRequest(
                "  Kiran ", " Rao  ", "  Kiran.Rao@Example.COM ", "+91-9000011111",
                "Backend Engineer", "Acme", "Bengaluru, India",
                new BigDecimal("4.5"), new BigDecimal("50000"), "usd",
                CandidateStatus.NEW, CandidateSource.REFERRAL,
                "https://linkedin.com/in/kiran-rao", null, "Strong Java developer",
                List.of("  Java ", "JAVA", "Spring   Boot")
        );

        Skill existingJava = new Skill("java");
        when(candidateRepository.existsByEmailIgnoreCase("kiran.rao@example.com")).thenReturn(false);
        when(skillRepository.findByNameIn(List.of("java", "spring boot"))).thenReturn(List.of(existingJava));
        when(skillRepository.save(any(Skill.class))).thenAnswer(inv -> inv.getArgument(0));
        when(candidateRepository.save(any(Candidate.class))).thenAnswer(inv -> inv.getArgument(0));

        CandidateResponse response = candidateService.createCandidate(request);

        assertThat(response.firstName()).isEqualTo("Kiran");
        assertThat(response.lastName()).isEqualTo("Rao");
        assertThat(response.email()).isEqualTo("kiran.rao@example.com");
        assertThat(response.currency()).isEqualTo("USD");
        assertThat(response.skills()).containsExactly("java", "spring boot");
        assertThat(response.createdAt()).isEqualTo(FIXED_NOW);
    }

    @Test
    void createCandidateThrowsOnDuplicateEmail() {
        CreateCandidateRequest request = new CreateCandidateRequest(
                "Kiran", "Rao", "dup@example.com", null, null, null, null,
                BigDecimal.ONE, null, "USD", null, null, null, null, null, List.of()
        );
        when(candidateRepository.existsByEmailIgnoreCase("dup@example.com")).thenReturn(true);

        assertThatThrownBy(() -> candidateService.createCandidate(request))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    void updateStatusRejectsInvalidTransition() {
        UUID id = UUID.randomUUID();
        Candidate candidate = new Candidate(id, FIXED_NOW);
        candidate.setStatus(CandidateStatus.NEW);
        when(candidateRepository.findById(id)).thenReturn(Optional.of(candidate));

        assertThatThrownBy(() -> candidateService.updateStatus(id, new UpdateStatusRequest(CandidateStatus.HIRED, null)))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void updateCandidateRejectsStaleVersion() {
        UUID id = UUID.randomUUID();
        Candidate candidate = new Candidate(id, FIXED_NOW);
        candidate.setStatus(CandidateStatus.NEW);
        // candidate.getVersion() is null until persisted; simulate version mismatch with 5L
        when(candidateRepository.findById(id)).thenReturn(Optional.of(candidate));

        UpdateCandidateRequest request = new UpdateCandidateRequest(
                "A", "B", "a@example.com", null, null, null, null,
                BigDecimal.ONE, null, "USD", CandidateStatus.NEW, CandidateSource.OTHER,
                null, null, null, List.of(), 5L
        );

        assertThatThrownBy(() -> candidateService.updateCandidate(id, request))
                .isInstanceOf(OptimisticConflictException.class);
    }

    @Test
    void deleteCandidateSetsDeletedAtAndEpoch() {
        UUID id = UUID.randomUUID();
        Candidate candidate = new Candidate(id, FIXED_NOW);
        when(candidateRepository.findById(id)).thenReturn(Optional.of(candidate));

        candidateService.deleteCandidate(id);

        assertThat(candidate.getDeletedAt()).isEqualTo(FIXED_NOW);
        assertThat(candidate.getDeletedEpoch()).isEqualTo(FIXED_NOW.toEpochMilli());
        verify(candidateRepository).save(candidate);
    }

    @Test
    void getCandidateByIdThrowsNotFoundWhenMissing() {
        UUID id = UUID.randomUUID();
        when(candidateRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> candidateService.getCandidateById(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void searchRejectsInvertedExperienceRange() {
        CandidateSpecifications.SearchCriteria badCriteria = new CandidateSpecifications.SearchCriteria(
                null, null, null, null, List.of(), SkillMatchMode.ALL,
                new BigDecimal("10"), new BigDecimal("2"), null, null, null, null
        );

        assertThatThrownBy(() -> candidateService.searchCandidates(badCriteria, 0, 20, "createdAt", "desc"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("minExperience");
    }

    @Test
    void searchRejectsDisallowedSortField() {
        CandidateSpecifications.SearchCriteria criteria = new CandidateSpecifications.SearchCriteria(
                null, null, null, null, List.of(), SkillMatchMode.ALL,
                null, null, null, null, null, null
        );

        assertThatThrownBy(() -> candidateService.searchCandidates(criteria, 0, 20, "password", "asc"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("Invalid sortBy");
    }

    @Test
    void searchRejectsOversizedPageSize() {
        CandidateSpecifications.SearchCriteria criteria = new CandidateSpecifications.SearchCriteria(
                null, null, null, null, List.of(), SkillMatchMode.ALL,
                null, null, null, null, null, null
        );

        assertThatThrownBy(() -> candidateService.searchCandidates(criteria, 0, 500, "createdAt", "desc"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("size");
    }
}
