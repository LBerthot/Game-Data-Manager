package com.gamedata.service;

import com.gamedata.domain.entity.DataPackage;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.PackageType;
import com.gamedata.domain.entity.VersionDependency;
import com.gamedata.persistence.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Lifecycle of data versions: creation by full copy from a parent version,
 * activation of older versions for editing, and deletion under the fork/
 * dependent/Core protection rules.
 *
 * Invariants relied upon here:
 * — a version's parent always belongs to the same package, so a deletable
 *   non-last version always has a living parent to fall back to;
 * — a version that has forks (children) cannot be deleted, which keeps the
 *   parent chain unbroken.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataVersionService {

    private final DataVersionRepository dataVersionRepository;
    private final DataPackageRepository dataPackageRepository;
    private final VersionDependencyRepository versionDependencyRepository;
    private final VersionCopyService versionCopyService;
    private final VersionContextService versionContextService;

    private final ItemRepository itemRepository;
    private final MaterialRepository materialRepository;
    private final ResearchRepository researchRepository;
    private final AbilityRepository abilityRepository;
    private final SkillRepository skillRepository;
    private final CharacteristicRepository characteristicRepository;
    private final ResourceTypeRepository resourceTypeRepository;

    /** Result of a deletion: the UI needs to know whether the package went with it. */
    public record DeleteOutcome(DataVersion deletedVersion, boolean packageDeleted) {
    }

    // --- creation ---

    /**
     * Creates a new version in the parent's package by full-copying every row of
     * the parent. The new version gets the next version number of the package and
     * inherits the parent's dependency declarations.
     */
    @Transactional
    public DataVersion create(Long parentVersionId, String versionCode, String description) {
        if (versionCode == null || versionCode.isBlank()) {
            throw new IllegalArgumentException("Version code cannot be empty");
        }
        var parent = dataVersionRepository.findById(parentVersionId).orElseThrow(() -> new IllegalArgumentException("Parent version not found: " + parentVersionId));
        var pkg = parent.getDataPackage();
        var trimmedCode = versionCode.trim();
        if (dataVersionRepository.findByPackageIdAndVersionCode(pkg.getId(), trimmedCode).isPresent()) {
            throw new IllegalArgumentException("Version ".concat(trimmedCode).concat(" already exists in package ").concat(pkg.getCode()));
        }

        int nextNumber = dataVersionRepository.findLatestByPackageId(pkg.getId())
                .map(latest -> latest.getVersionNumber() + 1)
                .orElse(1);
        var version = DataVersion.builder()
                .dataPackage(pkg)
                .versionCode(trimmedCode)
                .versionNumber(nextNumber)
                .description(description)
                .parentVersion(parent)
                .activated(false)
                .build();
        dataVersionRepository.save(version);

        var stats = versionCopyService.copyRows(parent, version);
        inheritDependencies(parent, version);
        log.info("Created version {} ({}) in package {} — {} rows copied", version.getVersionCode(), version.getId(), pkg.getCode(), stats.total());
        return version;
    }

    private void inheritDependencies(DataVersion parent, DataVersion version) {
        for (var dependency : versionDependencyRepository.findByVersionId(parent.getId())) {
            versionDependencyRepository.save(VersionDependency.builder()
                    .version(version)
                    .dependsOnVersion(dependency.getDependsOnVersion())
                    .reason(dependency.getReason())
                    .build());
        }
    }

    // --- activation ---

    @Transactional
    public void setActivated(Long versionId, boolean activated) {
        var version = dataVersionRepository.findById(versionId).orElseThrow(() -> new IllegalArgumentException("Version not found: " + versionId));
        version.setActivated(activated);
        dataVersionRepository.save(version);
        log.info("Version {} ({}) {}", version.getVersionCode(), versionId, activated ? "activated" : "deactivated");
    }

    // --- deletion ---

    @Transactional(readOnly = true)
    public boolean versionCodeExists(Long packageId, String versionCode) {
        return dataVersionRepository.findByPackageIdAndVersionCode(packageId, versionCode).isPresent();
    }

    @Transactional(readOnly = true)
    public boolean isLastOfPackage(Long versionId) {
        var version = dataVersionRepository.findById(versionId)
                .orElseThrow(() -> new IllegalArgumentException("Version not found: " + versionId));
        return dataVersionRepository.findByPackageIdOrderByVersionNumber(version.getDataPackage().getId()).size() == 1;
    }

    /**
     * Deletes a version and every row it owns. Blocked when the version has forks
     * or dependents, or when it is the last version of the Core package. Deleting
     * the last version of a non-core package deletes the package as well. If the
     * deleted version was the active context, the context switches to the parent
     * version, or to the latest Core version for a root version.
     */
    @Transactional
    public DeleteOutcome delete(Long versionId) {
        var version = dataVersionRepository.findById(versionId)
                .orElseThrow(() -> new IllegalArgumentException("Version not found: " + versionId));
        var pkg = version.getDataPackage();
        var siblings = dataVersionRepository.findByPackageIdOrderByVersionNumber(pkg.getId());
        boolean lastOfPackage = siblings.size() == 1;

        if (lastOfPackage && pkg.getType() == PackageType.CORE) {
            throw new IllegalStateException("The Core package cannot be deleted");
        }
        if (dataVersionRepository.existsByParentVersionId(versionId)) {
            throw new IllegalStateException("Version ".concat(version.getVersionCode()).concat(" has forks — delete them first"));
        }
        var dependents = versionDependencyRepository.findByDependsOnVersionId(versionId);
        if (!dependents.isEmpty()) {
            throw new IllegalStateException("Version ".concat(version.getVersionCode()).concat(" is depended upon by ").concat(String.valueOf(dependents.size())).concat(" version(s)"));
        }

        // The context must leave the version before it is deleted: app_context
        // holds a hard FK to data_versions.
        boolean wasActive = versionContextService.getActiveVersionId().equals(versionId);
        if (wasActive) {
            var fallback = resolveFallback(version);
            versionContextService.switchTo(fallback.getId());
            log.info("Active version being deleted — context switched to {} ({})", fallback.getVersionCode(), fallback.getId());
        }

        purgeRows(versionId);
        versionDependencyRepository.deleteAll(versionDependencyRepository.findByVersionId(versionId));
        dataVersionRepository.delete(version);

        boolean packageDeleted = false;
        if (lastOfPackage) {
            dataPackageRepository.delete(pkg);
            packageDeleted = true;
            log.info("Package {} deleted with its last version", pkg.getCode());
        }
        return new DeleteOutcome(version, packageDeleted);
    }

    /**
     * The parent is guaranteed alive when present: having this version as a child
     * made it undeletable. A root version only exists alone in its package, so the
     * fallback for it is the latest Core version — which always exists since Core
     * cannot be deleted.
     */
    private DataVersion resolveFallback(DataVersion deleted) {
        if (deleted.getParentVersion() != null) {
            return deleted.getParentVersion();
        }
        var corePackage = dataPackageRepository.findByCode(DataPackage.CORE_CODE)
                .orElseThrow(() -> new IllegalStateException("Core package missing"));
        return dataVersionRepository.findLatestByPackageId(corePackage.getId())
                .orElseThrow(() -> new IllegalStateException("Core package has no version"));
    }

    /**
     * Rows are deleted in FK order. Skill deletion cascades to links, actions and
     * their distributions by design; abilities are purged explicitly first because
     * their skill reference is nullable and would escape the cascade.
     */
    private void purgeRows(Long versionId) {
        itemRepository.deleteAll(itemRepository.findAllByVersionIdOrderByTierAscNameAsc(versionId));
        materialRepository.deleteAll(materialRepository.findAllByVersionIdOrderByTierAscNameAsc(versionId));
        researchRepository.deleteAll(researchRepository.findAllWithSkill(versionId));
        abilityRepository.deleteAll(abilityRepository.findAllWithSkill(versionId));
        skillRepository.deleteAll(skillRepository.findAllByVersionIdOrderByNameAsc(versionId));
        characteristicRepository.deleteAll(characteristicRepository.findAllWithLinkedSkills(versionId));
        resourceTypeRepository.deleteAll(resourceTypeRepository.findAllWithMaterials(versionId));
    }

    // --- queries for the UI ---

    @Transactional(readOnly = true)
    public List<DataVersion> findAllWithPackage() {
        return dataVersionRepository.findAllWithPackage();
    }

    @Transactional(readOnly = true)
    public List<DataVersion> findByPackageId(Long packageId) {
        return dataVersionRepository.findByPackageIdOrderByVersionNumber(packageId);
    }
}
