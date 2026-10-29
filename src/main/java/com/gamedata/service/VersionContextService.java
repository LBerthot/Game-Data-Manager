package com.gamedata.service;

import com.gamedata.domain.entity.AppContext;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.VersionedEntity;
import com.gamedata.persistence.repository.AppContextRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Single source of truth for the active version. Exactly one row exists in
 * app_context; reads run inside the caller's transaction so the returned
 * version stays managed.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VersionContextService {

    private final AppContextRepository appContextRepository;

    @Transactional(readOnly = true)
    public DataVersion getActiveVersion() {
        return loadActiveVersion();
    }

    @Transactional(readOnly = true)
    public Long getActiveVersionId() {
        return loadActiveVersion().getId();
    }

    /**
     * Writes create-time version fields: version, provenance to self (null) and
     * modifiedSinceParent=false. Must be called exactly once, on creation.
     * Runs inside the caller's transaction (service create methods are @Transactional).
     */
    public void stampNew(VersionedEntity entity) {
        entity.setVersion(loadActiveVersion());
        entity.setModifiedSinceParent(false);
    }

    private DataVersion loadActiveVersion() {
        return appContextRepository.findByIdWithActiveVersion(AppContextRepository.ID_SINGLE_ROW)
                .map(AppContext::getActiveVersion)
                .orElseThrow(() -> new IllegalStateException("No active version in app_context — migration did not run"));
    }
}
