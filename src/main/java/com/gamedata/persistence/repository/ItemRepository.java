package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.Item;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ItemRepository extends JpaRepository<Item, Long> {

    Optional<Item> findByName(String name);

    boolean existsByCode(String code);

    Optional<Item> findByCode(String code);

    List<Item> findByTierOrderByName(Integer tier);

    List<Item> findByTypeOrderByTierAscNameAsc(String type);

    List<Item> findByResearchIdOrderByName(Long researchId);

    List<Item> findByNameContainingIgnoreCase(String searchTerm);

    List<Item> findAllByOrderByTierAscNameAsc();

    @Query("SELECT i FROM Item i LEFT JOIN FETCH i.materials LEFT JOIN FETCH i.resourceTypes LEFT JOIN FETCH i.research WHERE i.id = :id")
    Optional<Item> findByIdWithRelations(@Param("id") Long id);

    @Query("SELECT DISTINCT i FROM Item i LEFT JOIN FETCH i.materials LEFT JOIN FETCH i.resourceTypes LEFT JOIN FETCH i.research ORDER BY i.tier, i.name")
    List<Item> findAllWithRelations();

    @Query("SELECT i FROM Item i WHERE i.research IS NULL ORDER BY i.tier, i.name")
    List<Item> findItemsWithoutResearch();

    @Query("SELECT DISTINCT i.type FROM Item i ORDER BY i.type")
    List<String> findAllTypes();
}
