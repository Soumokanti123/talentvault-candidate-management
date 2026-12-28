package com.recruitcrm.candidates.repository;

import com.recruitcrm.candidates.domain.Skill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SkillRepository extends JpaRepository<Skill, UUID> {

    Optional<Skill> findByName(String name);

    List<Skill> findByNameIn(Collection<String> names);

    @Query("SELECT s.name FROM Skill s ORDER BY s.name ASC")
    List<String> findAllNamesSorted();
}
