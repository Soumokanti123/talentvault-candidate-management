package com.recruitcrm.candidates.repository;

import com.recruitcrm.candidates.domain.Candidate;
import com.recruitcrm.candidates.domain.CandidateStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface CandidateRepository extends JpaRepository<Candidate, UUID>, JpaSpecificationExecutor<Candidate> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, UUID id);

    @Query("SELECT c.status, COUNT(c) FROM Candidate c GROUP BY c.status")
    List<Object[]> countByStatus();

    @Query("SELECT AVG(c.yearsOfExperience) FROM Candidate c")
    BigDecimal averageExperience();

    long countByStatus(CandidateStatus status);
}
