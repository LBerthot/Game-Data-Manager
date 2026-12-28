package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.VersionDependency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface VersionDependencyRepository extends JpaRepository<VersionDependency, Long> {

    List<VersionDependency> findByVersionId(Long versionId);

    /** Dependencies with their target version and package fetched — safe to read outside a transaction. */
    @Query("SELECT d FROM VersionDependency d JOIN FETCH d.dependsOnVersion v JOIN FETCH v.dataPackage WHERE d.version.id = :versionId")
    List<VersionDependency> findByVersionIdWithTargets(@Param("versionId") Long versionId);

    List<VersionDependency> findByDependsOnVersionId(Long dependsOnVersionId);
}
