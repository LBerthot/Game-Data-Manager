package com.gamedata.service;

import com.gamedata.domain.entity.AppContext;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.VersionedEntity;
import com.gamedata.persistence.repository.AppContextRepository;
import com.gamedata.persistence.repository.DataVersionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Single source of truth for the active version. Exactly one row exists in
 * app_context; reads run inside the caller's transaction so the returned
 * version stays managed.
 * Also owns editability: a version is editable when it is the latest of its
 * package or has been explicitly activated. The rule lives here (and not in
 * DataVersionService) so that DataVersionService can use the context for
 * post-deletion switching without a circular dependency.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VersionContextService {

    private final AppContextRepository appContextRepository;
    private final DataVersionRepository dataVersionRepository;

    @Transactional(readOnly = true)
    public DataVersion getActiveVersion() {
        return loadActiveVersion();
    }

    @Transactional(readOnly = true)
    public Long getActiveVersionId() {
        return loadActiveVersion().getId();
    }

    /** Persists the new active version; every subsequent read and create targets it. */
    @Transactional
    public void switchTo(Long versionId) {
        var version = dataVersionRepository.findById(versionId).orElseThrow(() -> new IllegalArgumentException("Version not found: " + versionId));
        var context = appContextRepository.findById(AppContextRepository.ID_SINGLE_ROW)
                .orElseThrow(() -> new IllegalStateException("No app_context row — migration did not run"));
        context.setActiveVersion(version);
        appContextRepository.save(context);
        log.info("Active version switched to {} ({})", version.getVersionCode(), versionId);
    }

    /** A version is editable when it is the latest of its package or has been explicitly activated. */
    @Transactional(readOnly = true)
    public boolean isEditable(DataVersion version) {
        if (version.isActivated()) {
            return true;
        }
        return dataVersionRepository.findLatestByPackageId(version.getDataPackage().getId())
                .map(latest -> latest.getId().equals(version.getId()))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean isActiveVersionEditable() {
        return isEditable(loadActiveVersion());
    }

    /** Guard called by every mutating CRUD operation. */
    @Transactional(readOnly = true)
    public void assertActiveVersionEditable() {
        if (!isActiveVersionEditable()) {
            throw new IllegalStateException("The active version is read-only (not the latest of its package — activate it to edit)");
        }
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
