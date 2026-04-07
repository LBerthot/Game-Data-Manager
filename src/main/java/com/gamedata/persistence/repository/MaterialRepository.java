package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.Material;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MaterialRepository extends JpaRepository<Material, Long> {

    Optional<Material> findByName(String name);

    boolean existsByCode(String code);

    Optional<Material> findByCode(String code);

    List<Material> findByTierOrderByName(Integer tier);

    List<Material> findByResourceTypeIdOrderByName(Long resourceTypeId);

    List<Material> findByNameContainingIgnoreCase(String searchTerm);

    List<Material> findAllByOrderByTierAscNameAsc();

    @Query("SELECT m FROM Material m LEFT JOIN FETCH m.resourceType WHERE m.id = :id")
    Optional<Material> findByIdWithResourceType(@Param("id") Long id);

    @Query("SELECT DISTINCT m FROM Material m LEFT JOIN FETCH m.resourceType ORDER BY m.tier, m.name")
    List<Material> findAllWithResourceType();
}
