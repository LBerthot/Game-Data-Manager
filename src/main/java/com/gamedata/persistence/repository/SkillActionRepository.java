package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.SkillAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SkillActionRepository extends JpaRepository<SkillAction, Long> {

    @Query("SELECT DISTINCT a FROM SkillAction a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.distributions d LEFT JOIN FETCH d.characteristic WHERE a.skill.id = :skillId ORDER BY a.name")
    List<SkillAction> findBySkillIdWithDistributions(@Param("skillId") Long skillId);

    @Query("SELECT DISTINCT a FROM SkillAction a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.distributions d LEFT JOIN FETCH d.characteristic ORDER BY a.skill.name, a.name")
    List<SkillAction> findAllWithDistributions();

    @Query("SELECT DISTINCT a FROM SkillAction a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.distributions d LEFT JOIN FETCH d.characteristic WHERE a.id = :id")
    Optional<SkillAction> findByIdWithDistributions(@Param("id") Long id);

    @Query("SELECT COUNT(DISTINCT d.skillAction.id) FROM ActionCharacteristicDistribution d WHERE d.characteristic.id = :characteristicId")
    long countActionsByCharacteristicId(@Param("characteristicId") Long characteristicId);

    /** @return rows of (characteristicId, distinct action count) */
    @Query("SELECT d.characteristic.id, COUNT(DISTINCT d.skillAction.id) FROM ActionCharacteristicDistribution d GROUP BY d.characteristic.id")
    List<Object[]> countActionsPerCharacteristic();

    boolean existsByCode(String code);

    Optional<SkillAction> findByCode(String code);
}
