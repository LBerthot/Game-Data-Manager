package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.ResourceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ResourceTypeRepository extends JpaRepository<ResourceType, Long> {

    Optional<ResourceType> findByVersionIdAndName(Long versionId, String name);

    boolean existsByCodeAndVersionId(String code, Long versionId);

    Optional<ResourceType> findByCodeAndVersionId(String code, Long versionId);

    List<ResourceType> findByVersionIdAndNameContainingIgnoreCase(Long versionId, String searchTerm);

    @Query("SELECT DISTINCT r FROM ResourceType r LEFT JOIN FETCH r.materials WHERE r.version.id = :versionId ORDER BY r.name")
    List<ResourceType> findAllWithMaterials(@Param("versionId") Long versionId);

    @Query("SELECT r FROM ResourceType r LEFT JOIN FETCH r.materials WHERE r.id = :id")
    Optional<ResourceType> findByIdWithMaterials(@Param("id") Long id);
}
