package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.DataPackage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DataPackageRepository extends JpaRepository<DataPackage, Long> {

    Optional<DataPackage> findByCode(String code);
}
