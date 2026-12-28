package com.recruitcrm.candidates.repository;

import com.recruitcrm.candidates.domain.CandidateNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CandidateNoteRepository extends JpaRepository<CandidateNote, UUID> {

    List<CandidateNote> findByCandidateIdOrderByCreatedAtDesc(UUID candidateId);
}
