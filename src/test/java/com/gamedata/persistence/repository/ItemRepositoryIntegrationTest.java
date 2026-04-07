package com.gamedata.persistence.repository;

import com.gamedata.config.TestConfig;
import com.gamedata.domain.entity.Item;
import com.gamedata.domain.entity.Material;
import com.gamedata.domain.entity.Research;
import com.gamedata.domain.entity.ResourceType;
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

    @Test
    void save_shouldPersistItem() {
        var item = Item.builder()
                .code("SWORD")
                .name("Sword")
                .type("Weapon")
                .tier(1)
                .description("A sharp sword")
                .build();

        var saved = itemRepository.save(item);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getName()).isEqualTo("Sword");
    }

    @Test
    void findByName_shouldReturnItem() {
        var item = Item.builder().code("SHIELD").name("Shield").type("Armor").tier(2).build();
        itemRepository.save(item);

        var found = itemRepository.findByName("Shield");

        assertThat(found).isPresent();
        assertThat(found.get().getType()).isEqualTo("Armor");
    }

    @Test
    void findByTierOrderByName_shouldReturnItemsOfTier() {
        var item1 = Item.builder().code("DAGGER").name("Dagger").type("Weapon").tier(1).build();
        var item2 = Item.builder().code("SWORD").name("Sword").type("Weapon").tier(1).build();
        var item3 = Item.builder().code("AXE").name("Axe").type("Weapon").tier(2).build();
        itemRepository.save(item1);
        itemRepository.save(item2);
        itemRepository.save(item3);

        var found = itemRepository.findByTierOrderByName(1);

        assertThat(found).hasSize(2);
        assertThat(found.get(0).getName()).isEqualTo("Dagger");
        assertThat(found.get(1).getName()).isEqualTo("Sword");
    }

    @Test
    void findByTypeOrderByTierAscNameAsc_shouldReturnItemsOfType() {
        var item1 = Item.builder().code("HELMET").name("Helmet").type("Armor").tier(2).build();
        var item2 = Item.builder().code("BOOTS").name("Boots").type("Armor").tier(1).build();
        itemRepository.save(item1);
        itemRepository.save(item2);

        var found = itemRepository.findByTypeOrderByTierAscNameAsc("Armor");

        assertThat(found).hasSize(2);
        assertThat(found.get(0).getName()).isEqualTo("Boots");
        assertThat(found.get(1).getName()).isEqualTo("Helmet");
    }

    @Test
    void findByNameContainingIgnoreCase_shouldReturnMatchingItems() {
        var item1 = Item.builder().code("IRON_SWORD").name("Iron Sword").type("Weapon").tier(1).build();
        var item2 = Item.builder().code("IRON_SHIELD").name("IRON SHIELD").type("Armor").tier(2).build();
        itemRepository.save(item1);
        itemRepository.save(item2);

        var found = itemRepository.findByNameContainingIgnoreCase("iron");

        assertThat(found).hasSize(2);
    }

    @Test
    void findAllTypes_shouldReturnDistinctTypes() {
        var item1 = Item.builder().code("SWORD").name("Sword").type("Weapon").tier(1).build();
        var item2 = Item.builder().code("SHIELD").name("Shield").type("Armor").tier(1).build();
        var item3 = Item.builder().code("AXE").name("Axe").type("Weapon").tier(2).build();
        itemRepository.save(item1);
        itemRepository.save(item2);
        itemRepository.save(item3);

        var types = itemRepository.findAllTypes();

        assertThat(types).containsExactlyInAnyOrder("Armor", "Weapon");
    }

    @Test
    void findItemsWithoutResearch_shouldReturnOrphanItems() {
        var research = Research.builder().code("COMBAT").name("Combat").tier(1).build();
        var savedResearch = researchRepository.save(research);

        var itemWithResearch = Item.builder().code("SWORD").name("Sword").type("Weapon").tier(1).research(savedResearch).build();
        var itemWithoutResearch = Item.builder().code("ORPHAN").name("Orphan").type("Misc").tier(1).build();
        itemRepository.save(itemWithResearch);
        itemRepository.save(itemWithoutResearch);

        var found = itemRepository.findItemsWithoutResearch();

        assertThat(found).hasSize(1);
        assertThat(found.getFirst().getName()).isEqualTo("Orphan");
    }

    @Test
    void findByIdWithRelations_shouldFetchAllRelations() {
        var material = Material.builder().code("IRON").name("Iron").tier(1).build();
        var savedMaterial = materialRepository.save(material);

        var resourceType = ResourceType.builder().code("METAL").name("Metal").build();
        var savedRt = resourceTypeRepository.save(resourceType);

        var research = Research.builder().code("COMBAT").name("Combat").tier(1).build();
        var savedResearch = researchRepository.save(research);

        var item = Item.builder()
                .code("SWORD")
                .name("Sword")
                .type("Weapon")
                .tier(1)
                .materials(Set.of(savedMaterial))
                .resourceTypes(Set.of(savedRt))
                .research(savedResearch)
                .build();
        var saved = itemRepository.save(item);

        var found = itemRepository.findByIdWithRelations(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getMaterials()).isNotEmpty();
        assertThat(found.get().getResourceTypes()).isNotEmpty();
        assertThat(found.get().getResearch()).isNotNull();
    }
}
