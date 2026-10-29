package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.VersionDependency;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VersionDependencyRepository extends JpaRepository<VersionDependency, Long> {

    List<VersionDependency> findByVersionId(Long versionId);

    List<VersionDependency> findByDependsOnVersionId(Long dependsOnVersionId);
}
