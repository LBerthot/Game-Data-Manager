package com.gamedata.persistence.repository;

import com.gamedata.config.TestConfig;
import com.gamedata.domain.entity.DataPackage;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.Item;
import com.gamedata.domain.entity.PackageType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfig.class)
@Transactional
class VersionScopedUniquenessIntegrationTest {

    @Autowired
    private DataPackageRepository dataPackageRepository;

    @Autowired
    private DataVersionRepository dataVersionRepository;

    @Autowired
    private ItemRepository itemRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private DataVersion v1;
    private DataVersion v2;

    @BeforeEach
    void setUp() {
        var pkg = dataPackageRepository.save(DataPackage.builder()
                .code("CORE").name("Core").type(PackageType.CORE).build());
        v1 = dataVersionRepository.save(DataVersion.builder()
                .dataPackage(pkg).versionCode("1.0").versionNumber(1).build());
        v2 = dataVersionRepository.save(DataVersion.builder()
                .dataPackage(pkg).versionCode("2.0").versionNumber(2).build());
    }

    @Test
    void sameCodeInDifferentVersions_shouldPersist() {
        var itemV1 = Item.builder().code("SWORD").name("Sword v1").type("Weapon").tier(1).build();
        itemV1.setVersion(v1);
        var itemV2 = Item.builder().code("SWORD").name("Sword v2").type("Weapon").tier(1).build();
        itemV2.setVersion(v2);

        itemRepository.save(itemV1);
        itemRepository.save(itemV2);
        entityManager.flush();

        assertThat(itemRepository.findByCodeAndVersionId("SWORD", v1.getId())).isPresent();
        assertThat(itemRepository.findByCodeAndVersionId("SWORD", v2.getId())).isPresent();
    }

    @Test
    void sameCodeInSameVersion_shouldViolateConstraint() {
        var first = Item.builder().code("SWORD").name("Sword 1").type("Weapon").tier(1).build();
        first.setVersion(v1);
        var second = Item.builder().code("SWORD").name("Sword 2").type("Weapon").tier(1).build();
        second.setVersion(v1);

        itemRepository.save(first);

        // IDENTITY generation inserts eagerly — the composite (version_id, code)
        // unique constraint fires right on the second save.
        assertThatThrownBy(() -> itemRepository.save(second))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }
}
