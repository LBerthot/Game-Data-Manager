package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.Characteristic;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CharacteristicRepository extends JpaRepository<Characteristic, Long> {

    Optional<Characteristic> findByCode(String code);

    boolean existsByCode(String code);

    List<Characteristic> findByNameContainingIgnoreCase(String searchTerm);

    @Query("SELECT DISTINCT c FROM Characteristic c LEFT JOIN FETCH c.linkedSkills ORDER BY c.code")
    List<Characteristic> findAllWithLinkedSkills();

    @Query("SELECT c FROM Characteristic c LEFT JOIN FETCH c.linkedSkills WHERE c.id = :id")
    Optional<Characteristic> findByIdWithLinkedSkills(@Param("id") Long id);

}
