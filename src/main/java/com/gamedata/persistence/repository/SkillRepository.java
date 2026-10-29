package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.Skill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SkillRepository extends JpaRepository<Skill, Long> {

    Optional<Skill> findByVersionIdAndName(Long versionId, String name);

    boolean existsByCodeAndVersionId(String code, Long versionId);

    Optional<Skill> findByCodeAndVersionId(String code, Long versionId);

    List<Skill> findByVersionIdAndNameContainingIgnoreCase(Long versionId, String searchTerm);

    List<Skill> findAllByVersionIdOrderByNameAsc(Long versionId);

    List<Skill> findAllByVersionIdOrderByCodeAsc(Long versionId);

    @Query("SELECT DISTINCT s FROM Skill s " +
           "LEFT JOIN FETCH s.characteristicLinks cl " +
           "LEFT JOIN FETCH cl.characteristic " +
           "LEFT JOIN FETCH s.abilities " +
           "LEFT JOIN FETCH s.actions " +
           "WHERE s.version.id = :versionId " +
           "ORDER BY s.code")
    List<Skill> findAllWithRelations(@Param("versionId") Long versionId);

    @Query("SELECT DISTINCT s FROM Skill s " +
           "LEFT JOIN FETCH s.characteristicLinks cl " +
           "LEFT JOIN FETCH cl.characteristic " +
           "LEFT JOIN FETCH s.abilities " +
           "LEFT JOIN FETCH s.actions " +
           "WHERE s.id = :id")
    Optional<Skill> findByIdWithRelations(@Param("id") Long id);
}
