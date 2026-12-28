package com.gamedata.service;

import com.gamedata.domain.entity.DataPackage;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.PackageType;
import com.gamedata.domain.entity.VersionDependency;
import com.gamedata.persistence.repository.*;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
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

    private final EntityManager entityManager;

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
                    .priority(dependency.getPriority())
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
     * Rows are bulk-deleted leaf-first in a fixed FK order. Bulk JPQL bypasses
     * the persistence context entirely: no cascade interaction, no flush
     * ordering — a purge must not depend on the state of in-memory collections.
     * Join tables are cleaned with native SQL first since JPQL cannot address
     * them. The persistence context is not updated — purged entities must not
     * be reused within the same session afterwards.
     */
    private void purgeRows(Long versionId) {
        entityManager.createNativeQuery("DELETE FROM item_materials WHERE item_id IN (SELECT id FROM items WHERE version_id = :vid)").setParameter("vid", versionId).executeUpdate();
        entityManager.createNativeQuery("DELETE FROM item_resource_types WHERE item_id IN (SELECT id FROM items WHERE version_id = :vid)").setParameter("vid", versionId).executeUpdate();
        entityManager.createNativeQuery("DELETE FROM research_prerequisites WHERE research_id IN (SELECT id FROM researches WHERE version_id = :vid) OR prerequisite_id IN (SELECT id FROM researches WHERE version_id = :vid)").setParameter("vid", versionId).executeUpdate();
        bulkDelete("ActionCharacteristicDistribution", versionId);
        bulkDelete("SkillCharacteristicLink", versionId);
        bulkDelete("Item", versionId);
        bulkDelete("Material", versionId);
        bulkDelete("Research", versionId);
        bulkDelete("Ability", versionId);
        bulkDelete("SkillAction", versionId);
        bulkDelete("Skill", versionId);
        bulkDelete("Characteristic", versionId);
        bulkDelete("ResourceType", versionId);
    }

    private void bulkDelete(String entityName, Long versionId) {
        entityManager.createQuery("DELETE FROM ".concat(entityName).concat(" e WHERE e.version.id = :vid"))
                .setParameter("vid", versionId)
                .executeUpdate();
    }

    // --- dependencies ---

    @Transactional(readOnly = true)
    public List<VersionDependency> findDependencies(Long versionId) {
        return versionDependencyRepository.findByVersionIdWithTargets(versionId);
    }

    /**
     * Declares a new dependency of the version. Rejected when the target is the
     * version itself, belongs to the same package (a version already contains
     * its ancestors' rows), duplicates an already-declared package, or closes a
     * dependency cycle — the target transitively depending on this version.
     * The new dependency is inserted just before the Core base layer, which
     * always keeps the lowest priority.
     */
    @Transactional
    public VersionDependency addDependency(Long versionId, Long dependsOnVersionId, String reason) {
        if (versionId.equals(dependsOnVersionId)) {
            throw new IllegalArgumentException("A version cannot depend on itself");
        }
        var version = dataVersionRepository.findById(versionId)
                .orElseThrow(() -> new IllegalArgumentException("Version not found: ".concat(String.valueOf(versionId))));
        var dependsOn = dataVersionRepository.findById(dependsOnVersionId)
                .orElseThrow(() -> new IllegalArgumentException("Dependency version not found: ".concat(String.valueOf(dependsOnVersionId))));
        if (version.getDataPackage().getId().equals(dependsOn.getDataPackage().getId())) {
            throw new IllegalArgumentException("A version cannot depend on its own package");
        }
        if (!version.getDataPackage().getType().canDependOn(dependsOn.getDataPackage().getType())) {
            throw new IllegalArgumentException("A ".concat(version.getDataPackage().getType().name()).concat(" cannot depend on a ")
                    .concat(dependsOn.getDataPackage().getType().name()));
        }
        var existing = new ArrayList<>(versionDependencyRepository.findByVersionId(versionId));
        existing.sort(java.util.Comparator.comparing(dep -> dep.getPriority() == null ? Integer.MAX_VALUE : dep.getPriority()));
        for (var dependency : existing) {
            if (dependency.getDependsOnVersion().getDataPackage().getId().equals(dependsOn.getDataPackage().getId())) {
                throw new IllegalArgumentException("Package ".concat(dependsOn.getDataPackage().getCode()).concat(" is already a dependency"));
            }
        }
        if (transitivelyDependsOn(dependsOnVersionId, versionId)) {
            throw new IllegalArgumentException("Dependency cycle — ".concat(dependsOn.getDataPackage().getCode())
                    .concat(" ").concat(dependsOn.getVersionCode()).concat(" already depends on this version"));
        }

        // Insert before the Core layer when present: user dependencies always
        // outrank the base. Priorities are rewritten contiguously.
        int insertAt = existing.size();
        for (int i = 0; i < existing.size(); i++) {
            if (DataPackage.CORE_CODE.equals(existing.get(i).getDependsOnVersion().getDataPackage().getCode())) {
                insertAt = i;
                break;
            }
        }
        for (int i = insertAt; i < existing.size(); i++) {
            existing.get(i).setPriority(i + 1);
            versionDependencyRepository.save(existing.get(i));
        }
        var dependency = versionDependencyRepository.save(VersionDependency.builder()
                .version(version)
                .dependsOnVersion(dependsOn)
                .priority(insertAt)
                .reason(reason)
                .build());
        log.info("Version {} now depends on {} {} (priority {})", versionId,
                dependsOn.getDataPackage().getCode(), dependsOn.getVersionCode(), insertAt);
        return dependency;
    }

    /**
     * Removes a dependency declaration. The Core dependency of a non-core
     * package cannot be removed in this iteration — replacing the base layer
     * comes with the resynchronisation flow.
     */
    @Transactional
    public void removeDependency(Long dependencyId) {
        var dependency = versionDependencyRepository.findById(dependencyId)
                .orElseThrow(() -> new IllegalArgumentException("Dependency not found: ".concat(String.valueOf(dependencyId))));
        var dependsOn = dependency.getDependsOnVersion();
        if (DataPackage.CORE_CODE.equals(dependsOn.getDataPackage().getCode())
                && !DataPackage.CORE_CODE.equals(dependency.getVersion().getDataPackage().getCode())) {
            throw new IllegalStateException("The Core dependency cannot be removed — mods always build upon the core");
        }
        versionDependencyRepository.delete(dependency);
        log.info("Dependency {} removed", dependencyId);
    }

    /** Walks the dependency closure of {@code versionId} looking for {@code searchedId} — a hit means a cycle. */
    private boolean transitivelyDependsOn(Long versionId, Long searchedId) {
        var visited = new java.util.HashSet<Long>();
        var queue = new java.util.ArrayDeque<Long>();
        queue.add(versionId);
        while (!queue.isEmpty()) {
            var current = queue.poll();
            if (!visited.add(current)) {
                continue;
            }
            for (var dependency : versionDependencyRepository.findByVersionId(current)) {
                var next = dependency.getDependsOnVersion().getId();
                if (next.equals(searchedId)) {
                    return true;
                }
                queue.add(next);
            }
        }
        return false;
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
