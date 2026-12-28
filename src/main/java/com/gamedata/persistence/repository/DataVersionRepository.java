package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.DataVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DataVersionRepository extends JpaRepository<DataVersion, Long> {

    @Query("SELECT v FROM DataVersion v JOIN FETCH v.dataPackage WHERE v.dataPackage.id = :packageId ORDER BY v.versionNumber")
    List<DataVersion> findByPackageIdOrderByVersionNumber(@Param("packageId") Long packageId);

    @Query("SELECT v FROM DataVersion v JOIN FETCH v.dataPackage WHERE v.dataPackage.id = :packageId ORDER BY v.versionNumber DESC LIMIT 1")
    Optional<DataVersion> findLatestByPackageId(@Param("packageId") Long packageId);

    @Query("SELECT v FROM DataVersion v JOIN FETCH v.dataPackage WHERE v.dataPackage.id = :packageId AND v.versionCode = :versionCode")
    Optional<DataVersion> findByPackageIdAndVersionCode(@Param("packageId") Long packageId, @Param("versionCode") String versionCode);

    @Query("SELECT v FROM DataVersion v JOIN FETCH v.dataPackage ORDER BY v.dataPackage.name, v.versionNumber DESC")
    List<DataVersion> findAllWithPackage();

    boolean existsByParentVersionId(Long parentVersionId);
}
