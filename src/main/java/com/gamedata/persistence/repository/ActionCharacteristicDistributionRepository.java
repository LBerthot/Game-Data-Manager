package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.ActionCharacteristicDistribution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ActionCharacteristicDistributionRepository extends JpaRepository<ActionCharacteristicDistribution, Long> {

    @Query("SELECT d FROM ActionCharacteristicDistribution d JOIN FETCH d.skillAction JOIN FETCH d.characteristic WHERE d.version.id = :versionId")
    List<ActionCharacteristicDistribution> findAllByVersionIdWithRelations(@Param("versionId") Long versionId);
}
