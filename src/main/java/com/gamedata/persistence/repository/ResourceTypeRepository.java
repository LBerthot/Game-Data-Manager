package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.ResourceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ResourceTypeRepository extends JpaRepository<ResourceType, Long> {

    Optional<ResourceType> findByName(String name);

    boolean existsByCode(String code);

    Optional<ResourceType> findByCode(String code);

    List<ResourceType> findByNameContainingIgnoreCase(String searchTerm);

    @Query("SELECT DISTINCT r FROM ResourceType r LEFT JOIN FETCH r.materials ORDER BY r.name")
    List<ResourceType> findAllWithMaterials();

    @Query("SELECT r FROM ResourceType r LEFT JOIN FETCH r.materials WHERE r.id = :id")
    Optional<ResourceType> findByIdWithMaterials(Long id);
}
