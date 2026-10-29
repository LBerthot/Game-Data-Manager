package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.SkillAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SkillActionRepository extends JpaRepository<SkillAction, Long> {

    @Query("SELECT DISTINCT a FROM SkillAction a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.distributions d LEFT JOIN FETCH d.characteristic WHERE a.skill.id = :skillId AND a.version.id = :versionId ORDER BY a.name")
    List<SkillAction> findBySkillIdWithDistributions(@Param("skillId") Long skillId, @Param("versionId") Long versionId);

    @Query("SELECT DISTINCT a FROM SkillAction a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.distributions d LEFT JOIN FETCH d.characteristic WHERE a.version.id = :versionId ORDER BY a.skill.name, a.name")
    List<SkillAction> findAllWithDistributions(@Param("versionId") Long versionId);

    @Query("SELECT DISTINCT a FROM SkillAction a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.distributions d LEFT JOIN FETCH d.characteristic WHERE a.id = :id")
    Optional<SkillAction> findByIdWithDistributions(@Param("id") Long id);

    @Query("SELECT COUNT(DISTINCT d.skillAction.id) FROM ActionCharacteristicDistribution d WHERE d.characteristic.id = :characteristicId AND d.skillAction.version.id = :versionId")
    long countActionsByCharacteristicId(@Param("characteristicId") Long characteristicId, @Param("versionId") Long versionId);

    /** @return rows of (characteristicId, distinct action count) */
    @Query("SELECT d.characteristic.id, COUNT(DISTINCT d.skillAction.id) FROM ActionCharacteristicDistribution d WHERE d.skillAction.version.id = :versionId GROUP BY d.characteristic.id")
    List<Object[]> countActionsPerCharacteristic(@Param("versionId") Long versionId);

    boolean existsByCodeAndVersionId(String code, Long versionId);

    Optional<SkillAction> findByCodeAndVersionId(String code, Long versionId);
}
