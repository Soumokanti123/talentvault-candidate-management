package com.recruitcrm.candidates.service;

import com.recruitcrm.candidates.domain.Candidate;
import com.recruitcrm.candidates.domain.CandidateNote;
import com.recruitcrm.candidates.domain.CandidateSource;
import com.recruitcrm.candidates.domain.CandidateStatus;
import com.recruitcrm.candidates.domain.Skill;
import com.recruitcrm.candidates.domain.SkillMatchMode;
import com.recruitcrm.candidates.dto.CandidateNoteResponse;
import com.recruitcrm.candidates.dto.CandidateResponse;
import com.recruitcrm.candidates.dto.CandidateStatsResponse;
import com.recruitcrm.candidates.dto.CreateCandidateRequest;
import com.recruitcrm.candidates.dto.CreateNoteRequest;
import com.recruitcrm.candidates.dto.PagedResponse;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class CandidateService {

    private static final Logger log = LoggerFactory.getLogger(CandidateService.class);

    private static final Map<String, String> ALLOWED_SORT_FIELDS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "firstName", "firstName",
            "lastName", "lastName",
            "yearsOfExperience", "yearsOfExperience",
            "expectedSalary", "expectedSalary",
            "status", "status",
            "location", "location"
    );

    private static final int MAX_EXPORT_ROWS = 1000;

    private final CandidateRepository candidateRepository;
    private final SkillRepository skillRepository;
    private final CandidateNoteRepository noteRepository;
    private final CandidateMapper mapper;
    private final Clock clock;
    private final int defaultPageSize;
    private final int maxPageSize;

    public CandidateService(
            CandidateRepository candidateRepository,
            SkillRepository skillRepository,
            CandidateNoteRepository noteRepository,
            CandidateMapper mapper,
            Clock clock,
            @Value("${app.pagination.default-size:20}") int defaultPageSize,
            @Value("${app.pagination.max-size:100}") int maxPageSize
    ) {
        this.candidateRepository = candidateRepository;
        this.skillRepository = skillRepository;
        this.noteRepository = noteRepository;
        this.mapper = mapper;
        this.clock = clock;
        this.defaultPageSize = defaultPageSize;
        this.maxPageSize = maxPageSize;
    }

    @Transactional
    public CandidateResponse createCandidate(CreateCandidateRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        if (candidateRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException(normalizedEmail);
        }

        Instant now = clock.instant();
        Candidate candidate = new Candidate(UUID.randomUUID(), now);
        applyFields(
                candidate,
                request.firstName(),
                request.lastName(),
                normalizedEmail,
                request.phone(),
                request.currentTitle(),
                request.currentCompany(),
                request.location(),
                request.yearsOfExperience(),
                request.expectedSalary(),
                request.currency(),
                request.source(),
                request.linkedinUrl(),
                request.resumeUrl(),
                request.summary(),
                request.skills()
        );
        candidate.setStatus(request.status() != null ? request.status() : CandidateStatus.NEW);

        Candidate saved = candidateRepository.save(candidate);
        log.info("Created candidate id={} status={}", saved.getId(), saved.getStatus());
        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public CandidateResponse getCandidateById(UUID id) {
        Candidate candidate = findActiveCandidate(id);
        return mapper.toResponse(candidate);
    }

    @Transactional(readOnly = true)
    public PagedResponse<CandidateResponse> searchCandidates(
            CandidateSpecifications.SearchCriteria criteria,
            int page,
            Integer size,
            String sortBy,
            String sortDir
    ) {
        validateCriteria(criteria);
        Pageable pageable = buildPageable(page, size, sortBy, sortDir);
        Page<CandidateResponse> result = candidateRepository
                .findAll(CandidateSpecifications.withCriteria(criteria), pageable)
                .map(mapper::toResponse);
        return mapper.toPagedResponse(result);
    }

    @Transactional(readOnly = true)
    public List<CandidateResponse> exportCandidates(
            CandidateSpecifications.SearchCriteria criteria,
            String sortBy,
            String sortDir
    ) {
        validateCriteria(criteria);
        Sort sort = buildSort(sortBy, sortDir);
        return candidateRepository
                .findAll(CandidateSpecifications.withCriteria(criteria), PageRequest.of(0, MAX_EXPORT_ROWS, sort))
                .map(mapper::toResponse)
                .getContent();
    }

    @Transactional
    public CandidateResponse updateCandidate(UUID id, UpdateCandidateRequest request) {
        Candidate candidate = findActiveCandidate(id);
        verifyVersion(candidate, request.version());

        String normalizedEmail = normalizeEmail(request.email());
        if (candidateRepository.existsByEmailIgnoreCaseAndIdNot(normalizedEmail, id)) {
            throw new DuplicateEmailException(normalizedEmail);
        }

        if (request.status() != null && request.status() != candidate.getStatus()) {
            validateStatusTransition(candidate.getStatus(), request.status());
            candidate.setStatus(request.status());
        }

        applyFields(
                candidate,
                request.firstName(),
                request.lastName(),
                normalizedEmail,
                request.phone(),
                request.currentTitle(),
                request.currentCompany(),
                request.location(),
                request.yearsOfExperience(),
                request.expectedSalary(),
                request.currency(),
                request.source(),
                request.linkedinUrl(),
                request.resumeUrl(),
                request.summary(),
                request.skills()
        );
        candidate.markUpdated(clock.instant());

        Candidate saved = candidateRepository.saveAndFlush(candidate);
        log.info("Updated candidate id={} version={}", saved.getId(), saved.getVersion());
        return mapper.toResponse(saved);
    }

    @Transactional
    public CandidateResponse updateStatus(UUID id, UpdateStatusRequest request) {
        Candidate candidate = findActiveCandidate(id);
        verifyVersion(candidate, request.version());

        CandidateStatus current = candidate.getStatus();
        CandidateStatus target = request.status();
        validateStatusTransition(current, target);

        candidate.setStatus(target);
        candidate.markUpdated(clock.instant());

        Candidate saved = candidateRepository.saveAndFlush(candidate);
        log.info("Transitioned candidate id={} status={} -> {}", saved.getId(), current, target);
        return mapper.toResponse(saved);
    }

    @Transactional
    public void deleteCandidate(UUID id) {
        Candidate candidate = findActiveCandidate(id);
        candidate.markDeleted(clock.instant());
        candidateRepository.save(candidate);
        log.info("Soft-deleted candidate id={}", id);
    }

    @Transactional
    public CandidateNoteResponse addNote(UUID candidateId, CreateNoteRequest request) {
        Candidate candidate = findActiveCandidate(candidateId);
        CandidateNote note = new CandidateNote(
                candidate,
                request.author().trim(),
                request.content().trim(),
                clock.instant()
        );
        CandidateNote saved = noteRepository.save(note);
        candidate.markUpdated(saved.getCreatedAt());
        log.info("Added note id={} to candidate id={}", saved.getId(), candidateId);
        return mapper.toNoteResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CandidateNoteResponse> listNotes(UUID candidateId) {
        findActiveCandidate(candidateId);
        return noteRepository.findByCandidateIdOrderByCreatedAtDesc(candidateId).stream()
                .map(mapper::toNoteResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> listAllSkills() {
        return skillRepository.findAllNamesSorted();
    }

    @Transactional(readOnly = true)
    public CandidateStatsResponse getStats() {
        long total = candidateRepository.count();
        BigDecimal avgExp = candidateRepository.averageExperience();
        BigDecimal roundedAvg = avgExp == null
                ? BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP)
                : avgExp.setScale(1, RoundingMode.HALF_UP);

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (CandidateStatus s : CandidateStatus.values()) {
            byStatus.put(s.name(), 0L);
        }
        for (Object[] row : candidateRepository.countByStatus()) {
            CandidateStatus status = (CandidateStatus) row[0];
            Long count = (Long) row[1];
            byStatus.put(status.name(), count);
        }

        return new CandidateStatsResponse(total, roundedAvg, byStatus);
    }

    private Candidate findActiveCandidate(UUID id) {
        return candidateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate", id));
    }

    private void verifyVersion(Candidate candidate, Long expectedVersion) {
        if (expectedVersion != null && !Objects.equals(candidate.getVersion(), expectedVersion)) {
            throw new OptimisticConflictException(
                    "Expected version " + expectedVersion + " but current version is " + candidate.getVersion()
            );
        }
    }

    private void validateStatusTransition(CandidateStatus from, CandidateStatus to) {
        if (!from.canTransitionTo(to)) {
            throw new InvalidStatusTransitionException(from, to);
        }
    }

    private void validateCriteria(CandidateSpecifications.SearchCriteria criteria) {
        if (criteria.minExperience() != null && criteria.minExperience().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidFilterException("minExperience cannot be negative");
        }
        if (criteria.maxExperience() != null && criteria.maxExperience().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidFilterException("maxExperience cannot be negative");
        }
        if (criteria.minExperience() != null && criteria.maxExperience() != null
                && criteria.minExperience().compareTo(criteria.maxExperience()) > 0) {
            throw new InvalidFilterException("minExperience cannot be greater than maxExperience");
        }
        if (criteria.minExpectedSalary() != null && criteria.minExpectedSalary().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidFilterException("minExpectedSalary cannot be negative");
        }
        if (criteria.maxExpectedSalary() != null && criteria.maxExpectedSalary().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidFilterException("maxExpectedSalary cannot be negative");
        }
        if (criteria.minExpectedSalary() != null && criteria.maxExpectedSalary() != null
                && criteria.minExpectedSalary().compareTo(criteria.maxExpectedSalary()) > 0) {
            throw new InvalidFilterException("minExpectedSalary cannot be greater than maxExpectedSalary");
        }
        if (criteria.createdAfter() != null && criteria.createdBefore() != null
                && criteria.createdAfter().isAfter(criteria.createdBefore())) {
            throw new InvalidFilterException("createdAfter cannot be after createdBefore");
        }
    }

    private Pageable buildPageable(int page, Integer requestedSize, String sortBy, String sortDir) {
        if (page < 0) {
            throw new InvalidFilterException("page must be greater than or equal to 0");
        }
        int size = (requestedSize == null) ? defaultPageSize : requestedSize;
        if (size < 1 || size > maxPageSize) {
            throw new InvalidFilterException("size must be between 1 and " + maxPageSize);
        }
        return PageRequest.of(page, size, buildSort(sortBy, sortDir));
    }

    private Sort buildSort(String sortBy, String sortDir) {
        String key = (sortBy == null || sortBy.isBlank()) ? "createdAt" : sortBy.trim();
        String mappedProperty = ALLOWED_SORT_FIELDS.get(key);
        if (mappedProperty == null) {
            throw new InvalidFilterException(
                    "Invalid sortBy field '" + key + "'. Allowed values: " + ALLOWED_SORT_FIELDS.keySet().stream().sorted().toList()
            );
        }

        Sort.Direction direction;
        if (sortDir == null || sortDir.isBlank()) {
            direction = Sort.Direction.DESC;
        } else if ("asc".equalsIgnoreCase(sortDir.trim())) {
            direction = Sort.Direction.ASC;
        } else if ("desc".equalsIgnoreCase(sortDir.trim())) {
            direction = Sort.Direction.DESC;
        } else {
            throw new InvalidFilterException("Invalid sortDir '" + sortDir + "'. Allowed values: asc, desc");
        }

        // Secondary sort by id ensures deterministic pagination order across ties.
        return Sort.by(direction, mappedProperty).and(Sort.by(Sort.Direction.ASC, "id"));
    }

    private void applyFields(
            Candidate candidate,
            String firstName,
            String lastName,
            String normalizedEmail,
            String phone,
            String currentTitle,
            String currentCompany,
            String location,
            BigDecimal yearsOfExperience,
            BigDecimal expectedSalary,
            String currency,
            CandidateSource source,
            String linkedinUrl,
            String resumeUrl,
            String summary,
            List<String> skillNames
    ) {
        candidate.setFirstName(firstName.trim());
        candidate.setLastName(lastName.trim());
        candidate.setEmail(normalizedEmail);
        candidate.setPhone(blankToNull(phone));
        candidate.setCurrentTitle(blankToNull(currentTitle));
        candidate.setCurrentCompany(blankToNull(currentCompany));
        candidate.setLocation(blankToNull(location));
        candidate.setYearsOfExperience(yearsOfExperience != null ? yearsOfExperience : BigDecimal.ZERO);
        candidate.setExpectedSalary(expectedSalary);
        candidate.setCurrency(currency != null && !currency.isBlank()
                ? currency.trim().toUpperCase(Locale.ROOT)
                : "USD");
        candidate.setSource(source != null ? source : CandidateSource.OTHER);
        candidate.setLinkedinUrl(blankToNull(linkedinUrl));
        candidate.setResumeUrl(blankToNull(resumeUrl));
        candidate.setSummary(blankToNull(summary));
        candidate.replaceSkills(resolveSkills(skillNames));
    }

    private Set<Skill> resolveSkills(Collection<String> rawSkills) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return Set.of();
        }
        List<String> normalized = rawSkills.stream()
                .map(Skill::normalize)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();

        if (normalized.isEmpty()) {
            return Set.of();
        }

        Map<String, Skill> existing = new HashMap<>();
        for (Skill skill : skillRepository.findByNameIn(normalized)) {
            existing.put(skill.getName(), skill);
        }

        Set<Skill> resolved = new HashSet<>();
        for (String name : normalized) {
            Skill skill = existing.get(name);
            if (skill == null) {
                skill = skillRepository.save(new Skill(name));
            }
            resolved.add(skill);
        }
        return resolved;
    }

    public static SkillMatchMode parseSkillMatch(String rawMode) {
        try {
            return SkillMatchMode.fromString(rawMode);
        } catch (IllegalArgumentException ex) {
            throw new InvalidFilterException("Invalid skillMatch '" + rawMode + "'. Allowed values: ALL, ANY");
        }
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
