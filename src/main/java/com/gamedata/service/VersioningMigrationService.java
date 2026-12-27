package com.gamedata.service;

import com.gamedata.domain.entity.AppContext;
import com.gamedata.domain.entity.DataPackage;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.PackageType;
import com.gamedata.persistence.repository.AppContextRepository;
import com.gamedata.persistence.repository.DataPackageRepository;
import com.gamedata.persistence.repository.DataVersionRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One-shot migration to the versioned model, run after the entity manager is up
 * (hbm2ddl has already added the new columns/tables) and before the UI shows:
 * drop the legacy global UNIQUE(code) constraints, backfill every business row
 * into Core 1.0 and bootstrap the app_context singleton.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VersioningMigrationService {

    private static final List<String> VERSIONED_TABLES = List.of(
            "skills", "characteristics", "abilities", "skill_actions",
            "skill_characteristic_links", "action_characteristic_distributions",
            "researches", "items", "materials", "resource_types");

    private static final Set<String> CODE_COLUMN = Set.of("CODE");

    private final DataSource dataSource;
    private final EntityManager entityManager;
    private final DataPackageRepository dataPackageRepository;
    private final DataVersionRepository dataVersionRepository;
    private final AppContextRepository appContextRepository;

    @EventListener(ContextRefreshedEvent.class)
    @Transactional
    public void migrate() {
        dropGlobalCodeUniqueConstraints();
        var coreVersion = ensureCoreVersion();
        backfillVersions(coreVersion.getId());
        ensureAppContext(coreVersion);
    }

    private DataVersion ensureCoreVersion() {
        var pkg = dataPackageRepository.findByCode(DataPackage.CORE_CODE)
                .orElseGet(() -> {
                    log.info("Creating Core package");
                    return dataPackageRepository.save(DataPackage.builder()
                            .code(DataPackage.CORE_CODE)
                            .name("Core")
                            .type(PackageType.CORE)
                            .description("Core game data")
                            .build());
                });
        return dataVersionRepository.findByPackageIdAndVersionCode(pkg.getId(), DataVersion.INITIAL_VERSION_CODE)
                .orElseGet(() -> {
                    log.info("Creating version 1.0 for package {}", pkg.getCode());
                    return dataVersionRepository.save(DataVersion.builder()
                            .dataPackage(pkg)
                            .versionCode(DataVersion.INITIAL_VERSION_CODE)
                            .versionNumber(1)
                            .description("Initial version")
                            .build());
                });
    }

    private void backfillVersions(Long versionId) {
        int total = 0;
        for (var table : VERSIONED_TABLES) {
            int updated = entityManager.createNativeQuery(
                            "UPDATE " + table + " SET version_id = :versionId, modified_since_parent = FALSE WHERE version_id IS NULL")
                    .setParameter("versionId", versionId)
                    .executeUpdate();
            total += updated;
            if (updated > 0) {
                log.info("Backfilled {} row(s) of {} into Core 1.0", updated, table);
            }

            int repaired = entityManager.createNativeQuery(
                            "UPDATE " + table + " SET modified_since_parent = FALSE WHERE modified_since_parent IS NULL")
                    .executeUpdate();
            if (repaired > 0) {
                log.info("Repaired {} row(s) of {} with null modified_since_parent", repaired, table);
            }
        }
        log.info("Version backfill complete: {} row(s) attached to Core 1.0", total);
    }

    private void ensureAppContext(DataVersion coreVersion) {
        if (appContextRepository.findById(AppContextRepository.ID_SINGLE_ROW).isPresent()) {
            return;
        }
        var context = new AppContext();
        context.setId(AppContextRepository.ID_SINGLE_ROW);
        context.setActiveVersion(coreVersion);
        appContextRepository.save(context);
        log.info("Active version bootstrapped to Core {}", coreVersion.getVersionCode());
    }

    /**
     * hbm2ddl=update never drops constraints, so the legacy UNIQUE(code) indexes
     * created before versioning must be removed explicitly. An index is dropped
     * only when it is unique, not a primary key and covers exactly {code}.
     */
    private void dropGlobalCodeUniqueConstraints() {
        try (var connection = dataSource.getConnection()) {
            for (var index : findSingleColumnUniqueIndexes(connection)) {
                dropIndex(connection, index);
            }
        } catch (Exception e) {
            log.warn("Legacy unique-constraint cleanup skipped: {}", e.getMessage());
        }
    }

    private record UniqueIndex(String tableName, String indexName) {
    }

    private List<UniqueIndex> findSingleColumnUniqueIndexes(java.sql.Connection connection)
            throws java.sql.SQLException {
        var meta = connection.getMetaData();
        var result = new ArrayList<UniqueIndex>();
        for (var table : VERSIONED_TABLES) {
            Map<String, List<String>> columnsByIndex = new HashMap<>();
            try (var rs = meta.getIndexInfo(null, null, table.toUpperCase(), true, false)) {
                while (rs.next()) {
                    var indexName = rs.getString("INDEX_NAME");
                    var columnName = rs.getString("COLUMN_NAME");
                    var type = rs.getShort("TYPE");
                    if (indexName == null || columnName == null
                            || type == java.sql.DatabaseMetaData.tableIndexClustered
                            || indexName.toUpperCase().startsWith("PRIMARY_KEY")) {
                        continue;
                    }
                    columnsByIndex.computeIfAbsent(indexName, k -> new ArrayList<>()).add(columnName);
                }
            }
            for (var entry : columnsByIndex.entrySet()) {
                // Single-column unique index on CODE = legacy global constraint.
                // New version-scoped constraints cover {version_id, code} and are skipped.
                if (entry.getValue().size() == 1 && CODE_COLUMN.contains(entry.getValue().getFirst().toUpperCase())) {
                    result.add(new UniqueIndex(table, entry.getKey()));
                }
            }
        }
        return result;
    }

    /**
     * H2 names the backing index {@code <constraint>_INDEX_<hex table id>}, so an
     * index name from DatabaseMetaData is not necessarily the constraint name: try
     * the stripped constraint name, the raw name as constraint, then DROP INDEX.
     */
    private void dropIndex(java.sql.Connection connection, UniqueIndex index) throws java.sql.SQLException {
        var candidates = new ArrayList<String>();
        var stripped = index.indexName().replaceAll("_INDEX_[0-9A-Fa-f]+$", "");
        if (!stripped.equals(index.indexName())) {
            candidates.add("ALTER TABLE %s DROP CONSTRAINT %s".formatted(index.tableName(), stripped));
        }
        candidates.add("ALTER TABLE %s DROP CONSTRAINT %s".formatted(index.tableName(), index.indexName()));
        candidates.add("DROP INDEX %s".formatted(index.indexName()));

        for (var sql : candidates) {
            try (var stmt = connection.createStatement()) {
                stmt.execute(sql);
                log.info("Dropped legacy unique constraint {} on {} via [{}]", index.indexName(), index.tableName(), sql);
                return;
            } catch (java.sql.SQLException _) {
                // try the next candidate form
            }
        }
        throw new java.sql.SQLException("Could not drop unique index " + index.indexName() + " on " + index.tableName());
    }
}
