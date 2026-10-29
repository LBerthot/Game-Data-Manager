package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.AppContext;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AppContextRepository extends JpaRepository<AppContext, Long> {

    long ID_SINGLE_ROW = 1L;

    @Query("SELECT c FROM AppContext c JOIN FETCH c.activeVersion v JOIN FETCH v.dataPackage WHERE c.id = :id")
    Optional<AppContext> findByIdWithActiveVersion(@Param("id") Long id);
}
