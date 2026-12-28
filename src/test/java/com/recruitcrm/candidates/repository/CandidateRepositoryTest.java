package com.recruitcrm.candidates.repository;

import com.recruitcrm.candidates.domain.Candidate;
import com.recruitcrm.candidates.domain.CandidateSource;
import com.recruitcrm.candidates.domain.CandidateStatus;
import com.recruitcrm.candidates.domain.SkillMatchMode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:candidates_repo_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
})
class CandidateRepositoryTest {

    @Autowired
    private CandidateRepository candidateRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void freeTextSearchMatchesNameCompanyAndSkills() {
        CandidateSpecifications.SearchCriteria bySkill = new CandidateSpecifications.SearchCriteria(
                "kafka", null, null, null, List.of(), SkillMatchMode.ALL,
                null, null, null, null, null, null
        );
        Page<Candidate> kafkaMatches = candidateRepository.findAll(
                CandidateSpecifications.withCriteria(bySkill),
                PageRequest.of(0, 20)
        );
        assertThat(kafkaMatches.getContent())
                .extracting(Candidate::getEmail)
                .containsExactlyInAnyOrder("aarav.mehta@example.com", "daniel.okafor@example.com");
    }

    @Test
    void multiCriteriaFilterCombinesStatusExperienceAndAllSkillsWithoutDuplicates() {
        CandidateSpecifications.SearchCriteria criteria = new CandidateSpecifications.SearchCriteria(
                null,
                Set.of(CandidateStatus.INTERVIEW),
                Set.of(CandidateSource.LINKEDIN, CandidateSource.COMPANY_SITE),
                null,
                List.of("java", "spring boot", "postgresql"),
                SkillMatchMode.ALL,
                new BigDecimal("5.0"),
                new BigDecimal("9.0"),
                new BigDecimal("40000"),
                new BigDecimal("130000"),
                null,
                null
        );

        Page<Candidate> page = candidateRepository.findAll(
                CandidateSpecifications.withCriteria(criteria),
                PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "firstName"))
        );

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent())
                .extracting(Candidate::getFirstName)
                .containsExactly("Aarav", "Zara");
    }

    @Test
    void skillMatchAnyReturnsCandidatesWithAtLeastOneSkill() {
        CandidateSpecifications.SearchCriteria criteria = new CandidateSpecifications.SearchCriteria(
                null, null, null, null,
                List.of("vue.js", "terraform"),
                SkillMatchMode.ANY,
                null, null, null, null, null, null
        );

        Page<Candidate> page = candidateRepository.findAll(
                CandidateSpecifications.withCriteria(criteria),
                PageRequest.of(0, 20)
        );

        assertThat(page.getContent())
                .extracting(Candidate::getFirstName)
                .containsExactlyInAnyOrder("Sofia", "Liam", "Emma");
    }

    @Test
    void wildcardCharactersInSearchQueryAreEscapedSafely() {
        CandidateSpecifications.SearchCriteria criteria = new CandidateSpecifications.SearchCriteria(
                "100%_literal", null, null, null, List.of(), SkillMatchMode.ALL,
                null, null, null, null, null, null
        );
        Page<Candidate> page = candidateRepository.findAll(
                CandidateSpecifications.withCriteria(criteria),
                PageRequest.of(0, 20)
        );
        assertThat(page.getTotalElements()).isZero();
    }

    @Test
    void softDeletedCandidateIsExcludedAndEmailCanBeReused() {
        Candidate first = new Candidate(UUID.randomUUID(), Instant.now());
        first.setFirstName("Temp");
        first.setLastName("User");
        first.setEmail("reusable@example.com");
        first.setYearsOfExperience(BigDecimal.ONE);
        candidateRepository.saveAndFlush(first);

        first.markDeleted(Instant.now());
        candidateRepository.saveAndFlush(first);
        // Clear Hibernate L1 cache so findById executes SQL and applies @SQLRestriction.
        entityManager.clear();

        assertThat(candidateRepository.findById(first.getId())).isEmpty();
        assertThat(candidateRepository.existsByEmailIgnoreCase("reusable@example.com")).isFalse();

        Candidate recreated = new Candidate(UUID.randomUUID(), Instant.now());
        recreated.setFirstName("Temp");
        recreated.setLastName("Again");
        recreated.setEmail("reusable@example.com");
        recreated.setYearsOfExperience(new BigDecimal("2.0"));
        candidateRepository.saveAndFlush(recreated);

        assertThat(candidateRepository.existsByEmailIgnoreCase("reusable@example.com")).isTrue();
    }
}
