package com.gamedata.persistence.repository;

import com.gamedata.domain.entity.SkillCharacteristicLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SkillCharacteristicLinkRepository extends JpaRepository<SkillCharacteristicLink, Long> {

    @Query("SELECT l FROM SkillCharacteristicLink l JOIN FETCH l.skill JOIN FETCH l.characteristic WHERE l.version.id = :versionId")
    List<SkillCharacteristicLink> findAllByVersionIdWithRelations(@Param("versionId") Long versionId);
}
