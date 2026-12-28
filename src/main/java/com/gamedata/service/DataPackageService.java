package com.gamedata.service;

import com.gamedata.domain.entity.DataPackage;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.PackageType;
import com.gamedata.domain.entity.VersionDependency;
import com.gamedata.persistence.repository.DataPackageRepository;
import com.gamedata.persistence.repository.DataVersionRepository;
import com.gamedata.persistence.repository.VersionDependencyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Lifecycle of data packages: creation with its initial version full-copied
 * from the dependency versions, plus package metadata updates.
 *
 * A non-core package always depends on a Core version — the base layer every
 * mod builds upon. Dependencies are priority-ordered: the first declared wins
 * conflicts, the Core version is always appended last as the lowest layer.
 * Content is copied once at creation; dependencies added or removed afterwards
 * are declarative only (resynchronisation is a later iteration).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataPackageService {

    private final DataPackageRepository dataPackageRepository;
    private final DataVersionRepository dataVersionRepository;
    private final VersionDependencyRepository versionDependencyRepository;
    private final VersionCopyService versionCopyService;

    public record CreateOutcome(DataPackage dataPackage, DataVersion initialVersion, List<VersionCopyService.CopyConflict> conflicts) {}

    // --- creation ---

    /**
     * The conflicts a package creation on these dependencies would produce —
     * to be confirmed by the user before calling {@link #create}.
     */
    @Transactional(readOnly = true)
    public List<VersionCopyService.CopyConflict> analyzeConflicts(Long coreVersionId, List<Long> orderedDepVersionIds) {
        return versionCopyService.analyzeConflicts(buildOrderedSources(coreVersionId, orderedDepVersionIds));
    }

    /**
     * Creates a package and its initial version 1.0, full-copied from the
     * dependency versions in priority order — declared dependencies first, the
     * mandatory Core layer last. The copy itself returns the conflicts it met,
     * which should match the confirmed {@link #analyzeConflicts} output.
     */
    @Transactional
    public CreateOutcome create(String code, String name, PackageType type, String description,
                                Long coreVersionId, List<Long> orderedDepVersionIds) {
        if (type == PackageType.CORE) {
            throw new IllegalArgumentException("The Core package is created by the migration — it cannot be recreated");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Package code cannot be empty");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Package name cannot be empty");
        }
        var trimmedCode = code.trim();
        if (dataPackageRepository.findByCode(trimmedCode).isPresent()) {
            throw new IllegalArgumentException("Package ".concat(trimmedCode).concat(" already exists"));
        }

        var orderedSources = buildOrderedSources(type, coreVersionId, orderedDepVersionIds);

        var pkg = dataPackageRepository.save(DataPackage.builder()
                .code(trimmedCode)
                .name(name.trim())
                .type(type)
                .description(description)
                .build());
        var version = dataVersionRepository.save(DataVersion.builder()
                .dataPackage(pkg)
                .versionCode(DataVersion.INITIAL_VERSION_CODE)
                .versionNumber(1)
                .description(description)
                .parentVersion(null)
                .activated(false)
                .build());

        var copyResult = versionCopyService.copyRowsMulti(version, orderedSources);
        for (int i = 0; i < orderedSources.size(); i++) {
            versionDependencyRepository.save(VersionDependency.builder()
                    .version(version)
                    .dependsOnVersion(orderedSources.get(i))
                    .priority(i)
                    .build());
        }
        log.info("Created package {} ({}) with version 1.0 — {} rows copied from {} dependencies",
                pkg.getCode(), pkg.getId(), copyResult.stats().total(), orderedSources.size());
        return new CreateOutcome(pkg, version, copyResult.conflicts());
    }

    /**
     * Declared dependencies in selection order, with the Core version appended
     * as the lowest layer. Validates that the core version belongs to the Core
     * package and that dependencies come from distinct non-core packages —
     * depending on two versions of one package is redundant since a version
     * already contains its ancestors' rows.
     */
    private List<DataVersion> buildOrderedSources(Long coreVersionId, List<Long> orderedDepVersionIds) {
        return buildOrderedSources(PackageType.MOD, coreVersionId, orderedDepVersionIds);
    }

    private List<DataVersion> buildOrderedSources(PackageType dependentType, Long coreVersionId, List<Long> orderedDepVersionIds) {
        var coreVersion = dataVersionRepository.findById(coreVersionId)
                .orElseThrow(() -> new IllegalArgumentException("Core version not found: ".concat(String.valueOf(coreVersionId))));
        if (!DataPackage.CORE_CODE.equals(coreVersion.getDataPackage().getCode())) {
            throw new IllegalArgumentException("Version ".concat(coreVersion.getVersionCode()).concat(" does not belong to the Core package"));
        }

        var orderedSources = new ArrayList<DataVersion>();
        var seenPackages = new HashSet<Long>();
        for (var depId : orderedDepVersionIds) {
            var dep = dataVersionRepository.findById(depId)
                    .orElseThrow(() -> new IllegalArgumentException("Dependency version not found: ".concat(String.valueOf(depId))));
            if (DataPackage.CORE_CODE.equals(dep.getDataPackage().getCode())) {
                throw new IllegalArgumentException("The Core dependency is selected separately — remove it from the dependency list");
            }
            if (!seenPackages.add(dep.getDataPackage().getId())) {
                throw new IllegalArgumentException("Several versions of package ".concat(dep.getDataPackage().getCode()).concat(" selected — pick only one"));
            }
            if (!dependentType.canDependOn(dep.getDataPackage().getType())) {
                throw new IllegalArgumentException("A ".concat(dependentType.name()).concat(" cannot depend on a ")
                        .concat(dep.getDataPackage().getType().name()).concat(" (package ").concat(dep.getDataPackage().getCode()).concat(")"));
            }
            orderedSources.add(dep);
        }
        orderedSources.add(coreVersion);
        return orderedSources;
    }

    // --- update ---

    @Transactional
    public DataPackage update(Long packageId, String name, String description) {
        var pkg = dataPackageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Package not found: ".concat(String.valueOf(packageId))));
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Package name cannot be empty");
        }
        pkg.setName(name.trim());
        pkg.setDescription(description);
        return dataPackageRepository.save(pkg);
    }

    // --- queries for the UI ---

    @Transactional(readOnly = true)
    public List<DataPackage> findAll() {
        return dataPackageRepository.findAll();
    }

    @Transactional(readOnly = true)
    public boolean codeExists(String code) {
        return dataPackageRepository.findByCode(code).isPresent();
    }
}
