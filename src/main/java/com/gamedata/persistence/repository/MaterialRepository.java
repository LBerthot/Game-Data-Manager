package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.Material;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MaterialRepository extends JpaRepository<Material, Long> {

    Optional<Material> findByVersionIdAndName(Long versionId, String name);

    boolean existsByCodeAndVersionId(String code, Long versionId);

    Optional<Material> findByCodeAndVersionId(String code, Long versionId);

    List<Material> findByVersionIdAndTierOrderByName(Long versionId, Integer tier);

    List<Material> findByVersionIdAndResourceTypeIdOrderByName(Long versionId, Long resourceTypeId);

    List<Material> findByVersionIdAndNameContainingIgnoreCase(Long versionId, String searchTerm);

    List<Material> findAllByVersionIdOrderByTierAscNameAsc(Long versionId);

    @Query("SELECT m FROM Material m LEFT JOIN FETCH m.resourceType WHERE m.id = :id")
    Optional<Material> findByIdWithResourceType(@Param("id") Long id);

    @Query("SELECT DISTINCT m FROM Material m LEFT JOIN FETCH m.resourceType WHERE m.version.id = :versionId ORDER BY m.tier, m.name")
    List<Material> findAllWithResourceType(@Param("versionId") Long versionId);
}
