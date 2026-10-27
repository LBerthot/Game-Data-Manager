package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.Skill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SkillRepository extends JpaRepository<Skill, Long> {

    Optional<Skill> findByName(String name);

    boolean existsByCode(String code);

    Optional<Skill> findByCode(String code);

    List<Skill> findByNameContainingIgnoreCase(String searchTerm);

    List<Skill> findAllByOrderByNameAsc();

    List<Skill> findAllByOrderByCodeAsc();

    @Query("SELECT DISTINCT s FROM Skill s " +
           "LEFT JOIN FETCH s.characteristicLinks cl " +
           "LEFT JOIN FETCH cl.characteristic " +
           "LEFT JOIN FETCH s.abilities " +
           "LEFT JOIN FETCH s.actions " +
           "ORDER BY s.code")
    List<Skill> findAllWithRelations();

    @Query("SELECT DISTINCT s FROM Skill s " +
           "LEFT JOIN FETCH s.characteristicLinks cl " +
           "LEFT JOIN FETCH cl.characteristic " +
           "LEFT JOIN FETCH s.abilities " +
           "LEFT JOIN FETCH s.actions " +
           "WHERE s.id = :id")
    Optional<Skill> findByIdWithRelations(@Param("id") Long id);
}
