package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.Skill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SkillRepository extends JpaRepository<Skill, Long> {

    Optional<Skill> findByName(String name);

    List<Skill> findByNameContainingIgnoreCase(String searchTerm);

    List<Skill> findAllByOrderByNameAsc();
}
