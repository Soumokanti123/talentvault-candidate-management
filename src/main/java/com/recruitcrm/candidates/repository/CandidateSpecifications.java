package com.recruitcrm.candidates.repository;

import com.recruitcrm.candidates.domain.Candidate;
import com.recruitcrm.candidates.domain.CandidateSource;
import com.recruitcrm.candidates.domain.CandidateStatus;
import com.recruitcrm.candidates.domain.Skill;
import com.recruitcrm.candidates.domain.SkillMatchMode;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Type-safe, parameterized JPA Specifications for searching and filtering candidates.
 * Uses EXISTS subqueries for skill matching to prevent duplicate rows and keep pagination counts exact.
 */
public final class CandidateSpecifications {

    private static final char LIKE_ESCAPE_CHAR = '\\';

    private CandidateSpecifications() {
    }

    public record SearchCriteria(
            String query,
            Set<CandidateStatus> statuses,
            Set<CandidateSource> sources,
            String location,
            List<String> skills,
            SkillMatchMode skillMatchMode,
            BigDecimal minExperience,
            BigDecimal maxExperience,
            BigDecimal minExpectedSalary,
            BigDecimal maxExpectedSalary,
            Instant createdAfter,
            Instant createdBefore
    ) {
    }

    public static Specification<Candidate> withCriteria(SearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (hasText(criteria.query())) {
                String pattern = containsPattern(criteria.query());
                predicates.add(cb.or(
                        likeIgnoreCase(cb, root.get("firstName"), pattern),
                        likeIgnoreCase(cb, root.get("lastName"), pattern),
                        likeIgnoreCase(cb, cb.concat(cb.concat(root.get("firstName"), " "), root.get("lastName")), pattern),
                        likeIgnoreCase(cb, root.get("email"), pattern),
                        likeIgnoreCase(cb, root.get("currentTitle"), pattern),
                        likeIgnoreCase(cb, root.get("currentCompany"), pattern),
                        likeIgnoreCase(cb, root.get("location"), pattern),
                        likeIgnoreCase(cb, root.get("summary"), pattern),
                        hasSkillMatching(root, query, cb, pattern)
                ));
            }

            if (criteria.statuses() != null && !criteria.statuses().isEmpty()) {
                predicates.add(root.get("status").in(criteria.statuses()));
            }

            if (criteria.sources() != null && !criteria.sources().isEmpty()) {
                predicates.add(root.get("source").in(criteria.sources()));
            }

            if (hasText(criteria.location())) {
                predicates.add(likeIgnoreCase(cb, root.get("location"), containsPattern(criteria.location())));
            }

            if (criteria.minExperience() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("yearsOfExperience"), criteria.minExperience()));
            }
            if (criteria.maxExperience() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("yearsOfExperience"), criteria.maxExperience()));
            }

            if (criteria.minExpectedSalary() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("expectedSalary"), criteria.minExpectedSalary()));
            }
            if (criteria.maxExpectedSalary() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("expectedSalary"), criteria.maxExpectedSalary()));
            }

            if (criteria.createdAfter() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), criteria.createdAfter()));
            }
            if (criteria.createdBefore() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), criteria.createdBefore()));
            }

            List<String> normalizedSkills = criteria.skills() == null ? List.of() : criteria.skills().stream()
                    .map(Skill::normalize)
                    .filter(s -> !s.isEmpty())
                    .distinct()
                    .toList();

            if (!normalizedSkills.isEmpty()) {
                SkillMatchMode mode = criteria.skillMatchMode() != null ? criteria.skillMatchMode() : SkillMatchMode.ALL;
                if (mode == SkillMatchMode.ANY) {
                    predicates.add(hasAnySkill(root, query, cb, normalizedSkills));
                } else {
                    for (String skill : normalizedSkills) {
                        predicates.add(hasExactSkill(root, query, cb, skill));
                    }
                }
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Predicate hasSkillMatching(
            Root<Candidate> root,
            jakarta.persistence.criteria.CriteriaQuery<?> query,
            CriteriaBuilder cb,
            String likePattern
    ) {
        Subquery<UUID> subquery = query.subquery(UUID.class);
        Root<Candidate> subRoot = subquery.from(Candidate.class);
        Join<Candidate, Skill> skillJoin = subRoot.join("skills");
        subquery.select(subRoot.get("id"))
                .where(
                        cb.equal(subRoot.get("id"), root.get("id")),
                        likeIgnoreCase(cb, skillJoin.get("name"), likePattern)
                );
        return cb.exists(subquery);
    }

    private static Predicate hasAnySkill(
            Root<Candidate> root,
            jakarta.persistence.criteria.CriteriaQuery<?> query,
            CriteriaBuilder cb,
            Collection<String> normalizedSkills
    ) {
        Subquery<UUID> subquery = query.subquery(UUID.class);
        Root<Candidate> subRoot = subquery.from(Candidate.class);
        Join<Candidate, Skill> skillJoin = subRoot.join("skills");
        subquery.select(subRoot.get("id"))
                .where(
                        cb.equal(subRoot.get("id"), root.get("id")),
                        skillJoin.get("name").in(normalizedSkills)
                );
        return cb.exists(subquery);
    }

    private static Predicate hasExactSkill(
            Root<Candidate> root,
            jakarta.persistence.criteria.CriteriaQuery<?> query,
            CriteriaBuilder cb,
            String normalizedSkill
    ) {
        Subquery<UUID> subquery = query.subquery(UUID.class);
        Root<Candidate> subRoot = subquery.from(Candidate.class);
        Join<Candidate, Skill> skillJoin = subRoot.join("skills");
        subquery.select(subRoot.get("id"))
                .where(
                        cb.equal(subRoot.get("id"), root.get("id")),
                        cb.equal(skillJoin.get("name"), normalizedSkill)
                );
        return cb.exists(subquery);
    }

    private static Predicate likeIgnoreCase(CriteriaBuilder cb, Expression<String> path, String escapedPattern) {
        return cb.like(cb.lower(path), escapedPattern, LIKE_ESCAPE_CHAR);
    }

    private static String containsPattern(String raw) {
        String escaped = raw.trim()
                .toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
