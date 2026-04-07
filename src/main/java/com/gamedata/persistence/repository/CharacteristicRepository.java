package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.Characteristic;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CharacteristicRepository extends JpaRepository<Characteristic, Long> {

    Optional<Characteristic> findByCode(String code);

    boolean existsByCode(String code);

    List<Characteristic> findByNameContainingIgnoreCase(String searchTerm);

    List<Characteristic> findAllByOrderByCodeAsc();
}
