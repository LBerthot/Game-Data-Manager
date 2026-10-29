package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.Research;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ResearchRepository extends JpaRepository<Research, Long> {

    Optional<Research> findByVersionIdAndName(Long versionId, String name);

    boolean existsByCodeAndVersionId(String code, Long versionId);

    Optional<Research> findByCodeAndVersionId(String code, Long versionId);

    @Query("SELECT DISTINCT r FROM Research r LEFT JOIN FETCH r.skill WHERE r.tier = :tier AND r.version.id = :versionId ORDER BY r.name")
    List<Research> findByTierWithSkill(@Param("tier") Integer tier, @Param("versionId") Long versionId);

    @Query("SELECT DISTINCT r FROM Research r LEFT JOIN FETCH r.skill WHERE r.skill.id = :skillId AND r.version.id = :versionId ORDER BY r.tier, r.name")
    List<Research> findBySkillIdWithSkill(@Param("skillId") Long skillId, @Param("versionId") Long versionId);

    @Query("SELECT DISTINCT r FROM Research r LEFT JOIN FETCH r.skill WHERE LOWER(r.name) LIKE LOWER(CONCAT('%', :searchTerm, '%')) AND r.version.id = :versionId")
    List<Research> findByNameContainingWithSkill(@Param("searchTerm") String searchTerm, @Param("versionId") Long versionId);

    @Query("SELECT DISTINCT r FROM Research r LEFT JOIN FETCH r.skill WHERE r.version.id = :versionId ORDER BY r.tier, r.name")
    List<Research> findAllWithSkill(@Param("versionId") Long versionId);

    @Query("SELECT r FROM Research r LEFT JOIN FETCH r.skill LEFT JOIN FETCH r.prerequisites LEFT JOIN FETCH r.unlockedItems WHERE r.id = :id")
    Optional<Research> findByIdWithRelations(@Param("id") Long id);

    @Query("SELECT DISTINCT r FROM Research r LEFT JOIN FETCH r.skill LEFT JOIN FETCH r.prerequisites WHERE r.version.id = :versionId ORDER BY r.tier, r.name")
    List<Research> findAllWithSkillAndPrerequisites(@Param("versionId") Long versionId);

    @Query("SELECT DISTINCT r FROM Research r LEFT JOIN FETCH r.unlockedItems WHERE r IN :researches")
    List<Research> fetchUnlockedItems(@Param("researches") List<Research> researches);

    @Query("SELECT DISTINCT r FROM Research r LEFT JOIN FETCH r.unlockedBy WHERE r IN :researches")
    List<Research> fetchUnlockedBy(@Param("researches") List<Research> researches);

    @Query("SELECT DISTINCT r FROM Research r LEFT JOIN FETCH r.skill WHERE r.prerequisites IS EMPTY AND r.version.id = :versionId ORDER BY r.tier, r.name")
    List<Research> findRootResearches(@Param("versionId") Long versionId);

    @Query("SELECT DISTINCT r FROM Research r LEFT JOIN FETCH r.skill JOIN r.prerequisites p WHERE p.id = :researchId AND r.version.id = :versionId ORDER BY r.tier, r.name")
    List<Research> findResearchesUnlockedBy(@Param("researchId") Long researchId, @Param("versionId") Long versionId);

    @Query("SELECT DISTINCT r FROM Research r LEFT JOIN FETCH r.skill WHERE r.prerequisites IS EMPTY AND r.unlockedItems IS EMPTY AND r.version.id = :versionId ORDER BY r.tier, r.name")
    List<Research> findIsolatedResearches(@Param("versionId") Long versionId);
}
