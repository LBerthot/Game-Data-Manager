package com.gamedata.persistence.repository;

import com.gamedata.config.TestConfig;
import com.gamedata.domain.entity.DataPackage;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.Material;
import com.gamedata.domain.entity.PackageType;
import com.gamedata.domain.entity.ResourceType;
import com.gamedata.domain.entity.VersionedEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.*;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfig.class)
@Transactional
class MaterialRepositoryIntegrationTest {

    @Autowired
    private MaterialRepository materialRepository;

    @Autowired
    private ResourceTypeRepository resourceTypeRepository;

    @Autowired
    private DataPackageRepository dataPackageRepository;

    @Autowired
    private DataVersionRepository dataVersionRepository;

    private DataVersion version;

    @BeforeEach
    void setUp() {
        var pkg = dataPackageRepository.save(DataPackage.builder().code("CORE").name("Core").type(PackageType.CORE).build());
        version = dataVersionRepository.save(DataVersion.builder().dataPackage(pkg).versionCode("1.0").versionNumber(1).build());
    }

    private <T extends VersionedEntity> T stamp(T entity) {
        entity.setVersion(version);
        return entity;
    }

    @Test
    void save_shouldPersistMaterial() {
        var material = Material.builder()
                .code("IRON")
                .name("Iron")
                .tier(1)
                .build();

        var saved = materialRepository.save(stamp(material));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getName()).isEqualTo("Iron");
    }

    @Test
    void findByName_shouldReturnMaterial() {
        var material = Material.builder().code("GOLD").name("Gold").tier(2).build();
        materialRepository.save(stamp(material));

        var found = materialRepository.findByVersionIdAndName(version.getId(), "Gold");

        assertThat(found).isPresent();
        assertThat(found.get().getTier()).isEqualTo(2);
    }

    @Test
    void findByTierOrderByName_shouldReturnMaterialsOfTier() {
        var material1 = Material.builder().code("IRON").name("Iron").tier(1).build();
        var material2 = Material.builder().code("COPPER").name("Copper").tier(1).build();
        var material3 = Material.builder().code("GOLD").name("Gold").tier(2).build();
        materialRepository.save(stamp(material1));
        materialRepository.save(stamp(material2));
        materialRepository.save(stamp(material3));

        var found = materialRepository.findByVersionIdAndTierOrderByName(version.getId(), 1);

        assertThat(found).hasSize(2);
        assertThat(found.get(0).getName()).isEqualTo("Copper");
        assertThat(found.get(1).getName()).isEqualTo("Iron");
    }

    @Test
    void findByResourceTypeIdOrderByName_shouldReturnMaterialsForResourceType() {
        var resourceType = ResourceType.builder().code("METAL").name("Metal").build();
        var savedRt = resourceTypeRepository.save(stamp(resourceType));

        var material = Material.builder().code("STEEL").name("Steel").tier(2).resourceType(savedRt).build();
        materialRepository.save(stamp(material));

        var found = materialRepository.findByVersionIdAndResourceTypeIdOrderByName(version.getId(), savedRt.getId());

        assertThat(found).hasSize(1);
        assertThat(found.getFirst().getName()).isEqualTo("Steel");
    }

    @Test
    void findByNameContainingIgnoreCase_shouldReturnMatchingMaterials() {
        var material1 = Material.builder().code("IRON_ORE").name("Iron Ore").tier(1).build();
        var material2 = Material.builder().code("IRON_BAR").name("IRON BAR").tier(2).build();
        materialRepository.save(stamp(material1));
        materialRepository.save(stamp(material2));

        var found = materialRepository.findByVersionIdAndNameContainingIgnoreCase(version.getId(), "iron");

        assertThat(found).hasSize(2);
    }

    @Test
    void findByIdWithResourceType_shouldFetchResourceType() {
        var resourceType = ResourceType.builder().code("METAL").name("Metal").build();
        var savedRt = resourceTypeRepository.save(stamp(resourceType));

        var material = Material.builder().code("IRON").name("Iron").tier(1).resourceType(savedRt).build();
        var saved = materialRepository.save(stamp(material));

        var found = materialRepository.findByIdWithResourceType(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getResourceType()).isNotNull();
        assertThat(found.get().getResourceType().getName()).isEqualTo("Metal");
    }
}
