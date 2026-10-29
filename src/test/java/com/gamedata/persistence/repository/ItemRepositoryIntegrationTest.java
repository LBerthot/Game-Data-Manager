package com.gamedata.persistence.repository;

import com.gamedata.config.TestConfig;
import com.gamedata.domain.entity.DataPackage;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.Item;
import com.gamedata.domain.entity.Material;
import com.gamedata.domain.entity.PackageType;
import com.gamedata.domain.entity.Research;
import com.gamedata.domain.entity.ResourceType;
import com.gamedata.domain.entity.VersionedEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.assertj.core.api.Assertions.*;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfig.class)
@Transactional
class ItemRepositoryIntegrationTest {

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private MaterialRepository materialRepository;

    @Autowired
    private ResourceTypeRepository resourceTypeRepository;

    @Autowired
    private ResearchRepository researchRepository;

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
    void save_shouldPersistItem() {
        var item = Item.builder()
                .code("SWORD")
                .name("Sword")
                .type("Weapon")
                .tier(1)
                .description("A sharp sword")
                .build();

        var saved = itemRepository.save(stamp(item));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getName()).isEqualTo("Sword");
    }

    @Test
    void findByName_shouldReturnItem() {
        var item = Item.builder().code("SHIELD").name("Shield").type("Armor").tier(2).build();
        itemRepository.save(stamp(item));

        var found = itemRepository.findByVersionIdAndName(version.getId(), "Shield");

        assertThat(found).isPresent();
        assertThat(found.get().getType()).isEqualTo("Armor");
    }

    @Test
    void findByTierOrderByName_shouldReturnItemsOfTier() {
        var item1 = Item.builder().code("DAGGER").name("Dagger").type("Weapon").tier(1).build();
        var item2 = Item.builder().code("SWORD").name("Sword").type("Weapon").tier(1).build();
        var item3 = Item.builder().code("AXE").name("Axe").type("Weapon").tier(2).build();
        itemRepository.save(stamp(item1));
        itemRepository.save(stamp(item2));
        itemRepository.save(stamp(item3));

        var found = itemRepository.findByVersionIdAndTierOrderByName(version.getId(), 1);

        assertThat(found).hasSize(2);
        assertThat(found.get(0).getName()).isEqualTo("Dagger");
        assertThat(found.get(1).getName()).isEqualTo("Sword");
    }

    @Test
    void findByTypeOrderByTierAscNameAsc_shouldReturnItemsOfType() {
        var item1 = Item.builder().code("HELMET").name("Helmet").type("Armor").tier(2).build();
        var item2 = Item.builder().code("BOOTS").name("Boots").type("Armor").tier(1).build();
        itemRepository.save(stamp(item1));
        itemRepository.save(stamp(item2));

        var found = itemRepository.findByVersionIdAndTypeOrderByTierAscNameAsc(version.getId(), "Armor");

        assertThat(found).hasSize(2);
        assertThat(found.get(0).getName()).isEqualTo("Boots");
        assertThat(found.get(1).getName()).isEqualTo("Helmet");
    }

    @Test
    void findByNameContainingIgnoreCase_shouldReturnMatchingItems() {
        var item1 = Item.builder().code("IRON_SWORD").name("Iron Sword").type("Weapon").tier(1).build();
        var item2 = Item.builder().code("IRON_SHIELD").name("IRON SHIELD").type("Armor").tier(2).build();
        itemRepository.save(stamp(item1));
        itemRepository.save(stamp(item2));

        var found = itemRepository.findByVersionIdAndNameContainingIgnoreCase(version.getId(), "iron");

        assertThat(found).hasSize(2);
    }

    @Test
    void findAllTypes_shouldReturnDistinctTypes() {
        var item1 = Item.builder().code("SWORD").name("Sword").type("Weapon").tier(1).build();
        var item2 = Item.builder().code("SHIELD").name("Shield").type("Armor").tier(1).build();
        var item3 = Item.builder().code("AXE").name("Axe").type("Weapon").tier(2).build();
        itemRepository.save(stamp(item1));
        itemRepository.save(stamp(item2));
        itemRepository.save(stamp(item3));

        var types = itemRepository.findAllTypes(version.getId());

        assertThat(types).containsExactlyInAnyOrder("Armor", "Weapon");
    }

    @Test
    void findItemsWithoutResearch_shouldReturnOrphanItems() {
        var research = Research.builder().code("COMBAT").name("Combat").tier(1).build();
        var savedResearch = researchRepository.save(stamp(research));

        var itemWithResearch = Item.builder().code("SWORD").name("Sword").type("Weapon").tier(1).research(savedResearch).build();
        var itemWithoutResearch = Item.builder().code("ORPHAN").name("Orphan").type("Misc").tier(1).build();
        itemRepository.save(stamp(itemWithResearch));
        itemRepository.save(stamp(itemWithoutResearch));

        var found = itemRepository.findItemsWithoutResearch(version.getId());

        assertThat(found).hasSize(1);
        assertThat(found.getFirst().getName()).isEqualTo("Orphan");
    }

    @Test
    void findByIdWithRelations_shouldFetchAllRelations() {
        var material = Material.builder().code("IRON").name("Iron").tier(1).build();
        var savedMaterial = materialRepository.save(stamp(material));

        var resourceType = ResourceType.builder().code("METAL").name("Metal").build();
        var savedRt = resourceTypeRepository.save(stamp(resourceType));

        var research = Research.builder().code("COMBAT").name("Combat").tier(1).build();
        var savedResearch = researchRepository.save(stamp(research));

        var item = Item.builder()
                .code("SWORD")
                .name("Sword")
                .type("Weapon")
                .tier(1)
                .materials(Set.of(savedMaterial))
                .resourceTypes(Set.of(savedRt))
                .research(savedResearch)
                .build();
        var saved = itemRepository.save(stamp(item));

        var found = itemRepository.findByIdWithRelations(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getMaterials()).isNotEmpty();
        assertThat(found.get().getResourceTypes()).isNotEmpty();
        assertThat(found.get().getResearch()).isNotNull();
    }
}
