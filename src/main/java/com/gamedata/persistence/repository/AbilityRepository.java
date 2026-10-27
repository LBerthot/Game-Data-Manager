package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.Ability;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AbilityRepository extends JpaRepository<Ability, Long> {

    @Query("SELECT a FROM Ability a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.characteristic ORDER BY a.code")
    List<Ability> findAllWithSkill();

    @Query("SELECT a FROM Ability a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.characteristic WHERE a.skill.id = :skillId ORDER BY a.unlockLevel")
    List<Ability> findBySkillIdWithSkill(@Param("skillId") Long skillId);

    @Query("SELECT a FROM Ability a LEFT JOIN FETCH a.skill LEFT JOIN FETCH a.characteristic WHERE a.id = :id")
    Optional<Ability> findByIdWithRelations(@Param("id") Long id);

    @Query("SELECT a.characteristic.id, COUNT(a.id) FROM Ability a WHERE a.characteristic IS NOT NULL GROUP BY a.characteristic.id")
    List<Object[]> countPerCharacteristic();

    long countBySkillId(Long skillId);

    boolean existsByCode(String code);

    Optional<Ability> findByCode(String code);
}
