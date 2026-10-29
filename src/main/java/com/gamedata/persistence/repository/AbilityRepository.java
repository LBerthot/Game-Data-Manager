package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.Ability;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AbilityRepository extends JpaRepository<Ability, Long> {

    @Query("SELECT a FROM Ability a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.characteristic WHERE a.version.id = :versionId ORDER BY a.code")
    List<Ability> findAllWithSkill(@Param("versionId") Long versionId);

    @Query("SELECT a FROM Ability a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.characteristic WHERE a.skill.id = :skillId AND a.version.id = :versionId ORDER BY a.unlockLevel")
    List<Ability> findBySkillIdWithSkill(@Param("skillId") Long skillId, @Param("versionId") Long versionId);

    @Query("SELECT a FROM Ability a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.characteristic WHERE a.id = :id")
    Optional<Ability> findByIdWithRelations(@Param("id") Long id);

    @Query("SELECT a.characteristic.id, COUNT(a.id) FROM Ability a WHERE a.characteristic IS NOT NULL AND a.version.id = :versionId GROUP BY a.characteristic.id")
    List<Object[]> countPerCharacteristic(@Param("versionId") Long versionId);

    long countBySkillIdAndVersionId(Long skillId, Long versionId);

    boolean existsByCodeAndVersionId(String code, Long versionId);

    Optional<Ability> findByCodeAndVersionId(String code, Long versionId);
}
