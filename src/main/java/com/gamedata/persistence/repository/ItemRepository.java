package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.Item;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ItemRepository extends JpaRepository<Item, Long> {

    Optional<Item> findByVersionIdAndName(Long versionId, String name);

    boolean existsByCodeAndVersionId(String code, Long versionId);

    Optional<Item> findByCodeAndVersionId(String code, Long versionId);

    List<Item> findByVersionIdAndTierOrderByName(Long versionId, Integer tier);

    List<Item> findByVersionIdAndTypeOrderByTierAscNameAsc(Long versionId, String type);

    List<Item> findByVersionIdAndResearchIdOrderByName(Long versionId, Long researchId);

    List<Item> findByVersionIdAndNameContainingIgnoreCase(Long versionId, String searchTerm);

    List<Item> findAllByVersionIdOrderByTierAscNameAsc(Long versionId);

    @Query("SELECT i FROM Item i LEFT JOIN FETCH i.materials LEFT JOIN FETCH i.resourceTypes LEFT JOIN FETCH i.research WHERE i.id = :id")
    Optional<Item> findByIdWithRelations(@Param("id") Long id);

    @Query("SELECT DISTINCT i FROM Item i LEFT JOIN FETCH i.materials LEFT JOIN FETCH i.resourceTypes LEFT JOIN FETCH i.research WHERE i.version.id = :versionId ORDER BY i.tier, i.name")
    List<Item> findAllWithRelations(@Param("versionId") Long versionId);

    @Query("SELECT i FROM Item i WHERE i.research IS NULL AND i.version.id = :versionId ORDER BY i.tier, i.name")
    List<Item> findItemsWithoutResearch(@Param("versionId") Long versionId);

    @Query("SELECT DISTINCT i.type FROM Item i WHERE i.version.id = :versionId ORDER BY i.type")
    List<String> findAllTypes(@Param("versionId") Long versionId);
}
