package com.gamedata.persistence.repository;

import com.gamedata.config.TestConfig;
import com.gamedata.domain.entity.AppContext;
import com.gamedata.domain.entity.DataPackage;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.Item;
import com.gamedata.domain.entity.PackageType;
import com.gamedata.service.VersioningMigrationService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfig.class)
@Transactional
class VersioningMigrationServiceIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private DataPackageRepository dataPackageRepository;

    @Autowired
    private DataVersionRepository dataVersionRepository;

    @Autowired
    private AppContextRepository appContextRepository;

    @Autowired
    private ItemRepository itemRepository;

    private VersioningMigrationService migrationService;

    @BeforeEach
    void setUp() {
        migrationService = new VersioningMigrationService(
                dataSource, entityManager, dataPackageRepository, dataVersionRepository, appContextRepository);
    }

    @Test
    void migrate_shouldBootstrapCorePackageVersionAndContext() {
        migrationService.migrate();

        var core = dataPackageRepository.findByCode(DataPackage.CORE_CODE);
        assertThat(core).isPresent();
        assertThat(core.get().getType()).isEqualTo(PackageType.CORE);

        var version = dataVersionRepository.findByPackageIdAndVersionCode(core.get().getId(), DataVersion.INITIAL_VERSION_CODE);
        assertThat(version).isPresent();
        assertThat(version.get().getVersionNumber()).isEqualTo(1);

        var context = appContextRepository.findByIdWithActiveVersion(1L);
        assertThat(context).isPresent();
        assertThat(context.get().getActiveVersion().getId()).isEqualTo(version.get().getId());
    }

    @Test
    void migrate_shouldBeIdempotent() {
        migrationService.migrate();
        migrationService.migrate();

        assertThat(dataPackageRepository.findAll()).hasSize(1);
        assertThat(dataVersionRepository.findAll()).hasSize(1);
        assertThat(appContextRepository.findAll()).hasSize(1);
    }

    @Test
    void migrate_shouldBackfillVersionlessRowsIntoCore() {
        var item = Item.builder().code("SWORD").name("Sword").type("Weapon").tier(1).build();
        itemRepository.save(item);
        entityManager.flush();
        entityManager.createNativeQuery(
                        "UPDATE items SET version_id = NULL, modified_since_parent = NULL WHERE id = :id")
                .setParameter("id", item.getId())
                .executeUpdate();
        entityManager.clear();

        migrationService.migrate();
        entityManager.clear();

        var reloaded = itemRepository.findById(item.getId());
        assertThat(reloaded).isPresent();
        var coreVersion = dataVersionRepository.findAll().getFirst();
        assertThat(reloaded.get().getVersion().getId()).isEqualTo(coreVersion.getId());
        assertThat(reloaded.get().isModifiedSinceParent()).isFalse();
    }

    @Test
    void migrate_shouldRepairNullModifiedFlagOnAlreadyVersionedRows() {
        migrationService.migrate();
        var coreVersion = dataVersionRepository.findAll().getFirst();
        var item = Item.builder().code("SWORD").name("Sword").type("Weapon").tier(1).build();
        itemRepository.save(item);
        entityManager.flush();
        entityManager.createNativeQuery(
                        "UPDATE items SET version_id = :versionId, modified_since_parent = NULL WHERE id = :id")
                .setParameter("versionId", coreVersion.getId())
                .setParameter("id", item.getId())
                .executeUpdate();
        entityManager.clear();

        migrationService.migrate();

        var nullFlags = ((Number) entityManager.createNativeQuery(
                        "SELECT COUNT(*) FROM items WHERE modified_since_parent IS NULL")
                .getSingleResult()).longValue();
        assertThat(nullFlags).isZero();
    }

    @Test
    void migrate_shouldKeepExistingContextWhenPresent() {
        var pkg = dataPackageRepository.save(DataPackage.builder()
                .code("MOD").name("Mod").type(PackageType.MOD).build());
        var otherVersion = dataVersionRepository.save(DataVersion.builder()
                .dataPackage(pkg).versionCode("2.0").versionNumber(2).build());
        var context = new AppContext();
        context.setId(AppContextRepository.ID_SINGLE_ROW);
        context.setActiveVersion(otherVersion);
        appContextRepository.save(context);

        migrationService.migrate();

        var reloaded = appContextRepository.findByIdWithActiveVersion(AppContextRepository.ID_SINGLE_ROW);
        assertThat(reloaded).isPresent();
        assertThat(reloaded.get().getActiveVersion().getId()).isEqualTo(otherVersion.getId());
    }

    @Test
    void migrate_shouldDropLegacySingleColumnUniqueOnCode() throws Exception {
        // Committed via a pooled connection, like a real legacy schema —
        // the migration reads constraint metadata on its own connection.
        try (var connection = dataSource.getConnection();
             var stmt = connection.createStatement()) {
            stmt.execute("ALTER TABLE items ADD CONSTRAINT legacy_items_code UNIQUE (code)");
        }

        migrationService.migrate();

        try (var connection = dataSource.getConnection();
             var rs = connection.getMetaData().getIndexInfo(null, null, "ITEMS", true, false)) {
            boolean legacyFound = false;
            while (rs.next()) {
                var indexName = rs.getString("INDEX_NAME");
                if (indexName != null && indexName.toUpperCase().startsWith("LEGACY_ITEMS_CODE")) {
                    legacyFound = true;
                }
            }
            assertThat(legacyFound).as("legacy global UNIQUE(code) constraint must be dropped").isFalse();
        }
    }
}
