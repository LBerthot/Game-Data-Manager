package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.Ability;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AbilityRepository extends JpaRepository<Ability, Long> {

    List<Ability> findBySkillIdOrderByUnlockLevel(Long skillId);

    @Query("SELECT a FROM Ability a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.characteristic ORDER BY a.code")
    List<Ability> findAllWithSkill();

    @Query("SELECT a FROM Ability a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.characteristic WHERE a.skill.id = :skillId ORDER BY a.unlockLevel")
    List<Ability> findBySkillIdWithSkill(@Param("skillId") Long skillId);

    @Query("SELECT a FROM Ability a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.characteristic WHERE a.characteristic.id = :characteristicId ORDER BY a.unlockLevel")
    List<Ability> findByCharacteristicIdWithSkill(@Param("characteristicId") Long characteristicId);

    long countBySkillId(Long skillId);

    long countByCharacteristicId(Long characteristicId);

    boolean existsByCode(String code);

    Optional<Ability> findByCode(String code);
}
