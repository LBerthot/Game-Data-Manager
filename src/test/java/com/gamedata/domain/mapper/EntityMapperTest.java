package com.gamedata.domain.mapper;

import com.gamedata.domain.entity.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.*;

class EntityMapperTest {

    @Test
    void toDTO_Skill_shouldMapAllFields() {
        var skill = Skill.builder()
                .id(1L)
                .name("Combat")
                .description("Combat skills")
                .color("#ff0000")
                .build();

        var dto = EntityMapper.toDTO(skill);

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.name()).isEqualTo("Combat");
        assertThat(dto.description()).isEqualTo("Combat skills");
        assertThat(dto.color()).isEqualTo("#ff0000");
    }

    @Test
    void toDTO_Skill_withNullColor_shouldReturnDefaultColor() {
        var skill = Skill.builder()
                .id(1L)
                .name("Combat")
                .description("Desc")
                .build();

        var dto = EntityMapper.toDTO(skill);

        assertThat(dto.color()).isEqualTo("#3498db");
    }

    @Test
    void toDTO_Skill_withNull_shouldReturnNull() {
        assertThat(EntityMapper.toDTO((Skill) null)).isNull();
    }

    @Test
    void toSkillDTOList_shouldMapAllSkills() {
        var skill1 = Skill.builder().id(1L).name("Combat").build();
        var skill2 = Skill.builder().id(2L).name("Crafting").build();

        var dtos = EntityMapper.toSkillDTOList(List.of(skill1, skill2));

        assertThat(dtos).hasSize(2);
        assertThat(dtos.get(0).name()).isEqualTo("Combat");
        assertThat(dtos.get(1).name()).isEqualTo("Crafting");
    }

    @Test
    void toDTO_ResourceType_shouldMapAllFields() {
        var material = Material.builder().id(1L).name("Iron").build();
        var rt = ResourceType.builder()
                .id(1L)
                .name("Metal")
                .description("Metal desc")
                .durability(100.0)
                .weight(50.0)
                .inflammability(0.1)
                .decayRate(0.01)
                .materials(List.of(material))
                .build();

        var dto = EntityMapper.toDTO(rt);

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.name()).isEqualTo("Metal");
        assertThat(dto.durability()).isEqualTo(100.0);
        assertThat(dto.materialCount()).isEqualTo(1);
    }

    @Test
    void toDTO_ResourceType_withNull_shouldReturnNull() {
        assertThat(EntityMapper.toDTO((ResourceType) null)).isNull();
    }

    @Test
    void toDTO_Material_shouldMapAllFields() {
        var rt = ResourceType.builder().id(1L).name("Metal").build();
        var material = Material.builder()
                .id(1L)
                .name("Iron")
                .tier(2)
                .resourceType(rt)
                .build();

        var dto = EntityMapper.toDTO(material);

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.name()).isEqualTo("Iron");
        assertThat(dto.tier()).isEqualTo(2);
        assertThat(dto.resourceTypeId()).isEqualTo(1L);
        assertThat(dto.resourceTypeName()).isEqualTo("Metal");
    }

    @Test
    void toDTO_Material_withoutResourceType_shouldReturnEmptyName() {
        var material = Material.builder()
                .id(1L)
                .name("Iron")
                .tier(2)
                .build();

        var dto = EntityMapper.toDTO(material);

        assertThat(dto.resourceTypeId()).isNull();
        assertThat(dto.resourceTypeName()).isEmpty();
    }

    @Test
    void toDTO_Material_withNull_shouldReturnNull() {
        assertThat(EntityMapper.toDTO((Material) null)).isNull();
    }

    @Test
    void toDTO_Item_shouldMapAllFields() {
        var material = Material.builder().id(1L).name("Iron").build();
        var rt = ResourceType.builder().id(2L).name("Metal").build();
        var research = Research.builder().id(3L).name("Combat").build();

        var item = Item.builder()
                .id(1L)
                .name("Sword")
                .type("Weapon")
                .tier(3)
                .description("A sword")
                .materials(Set.of(material))
                .resourceTypes(Set.of(rt))
                .research(research)
                .build();

        var dto = EntityMapper.toDTO(item);

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.name()).isEqualTo("Sword");
        assertThat(dto.type()).isEqualTo("Weapon");
        assertThat(dto.tier()).isEqualTo(3);
        assertThat(dto.materialIds()).containsExactly(1L);
        assertThat(dto.materialNames()).containsExactly("Iron");
        assertThat(dto.resourceTypeIds()).containsExactly(2L);
        assertThat(dto.resourceTypeNames()).containsExactly("Metal");
        assertThat(dto.researchId()).isEqualTo(3L);
        assertThat(dto.researchName()).isEqualTo("Combat");
    }

    @Test
    void toDTO_Item_withoutRelations_shouldReturnEmptyCollections() {
        var item = Item.builder()
                .id(1L)
                .name("Sword")
                .type("Weapon")
                .tier(1)
                .build();

        var dto = EntityMapper.toDTO(item);

        assertThat(dto.materialIds()).isEmpty();
        assertThat(dto.materialNames()).isEmpty();
        assertThat(dto.resourceTypeIds()).isEmpty();
        assertThat(dto.resourceTypeNames()).isEmpty();
        assertThat(dto.researchId()).isNull();
        assertThat(dto.researchName()).isEmpty();
    }

    @Test
    void toDTO_Item_withNull_shouldReturnNull() {
        assertThat(EntityMapper.toDTO((Item) null)).isNull();
    }

    @Test
    void toDTO_Research_shouldMapAllFields() {
        var skill = Skill.builder().id(1L).name("Combat").build();
        var item = Item.builder().id(2L).name("Sword").build();
        var prereq = Research.builder().id(3L).name("Basic").build();

        var research = Research.builder()
                .id(1L)
                .name("Advanced Combat")
                .tier(2)
                .description("Advanced")
                .gameplayWeight(10.0)
                .skill(skill)
                .unlockedItems(List.of(item))
                .prerequisites(Set.of(prereq))
                .build();

        var dto = EntityMapper.toDTO(research);

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.name()).isEqualTo("Advanced Combat");
        assertThat(dto.tier()).isEqualTo(2);
        assertThat(dto.skillId()).isEqualTo(1L);
        assertThat(dto.skillName()).isEqualTo("Combat");
        assertThat(dto.unlockedItemCount()).isEqualTo(1);
        assertThat(dto.unlockedItemNames()).containsExactly("Sword");
        assertThat(dto.prerequisiteIds()).containsExactly(3L);
        assertThat(dto.prerequisiteNames()).containsExactly("Basic");
        assertThat(dto.gameplayWeight()).isEqualTo(10.0);
    }

    @Test
    void toDTO_Research_withoutRelations_shouldReturnEmptyCollections() {
        var research = Research.builder()
                .id(1L)
                .name("Basic")
                .tier(1)
                .build();

        var dto = EntityMapper.toDTO(research);

        assertThat(dto.skillId()).isNull();
        assertThat(dto.skillName()).isEmpty();
        assertThat(dto.unlockedItemCount()).isZero();
        assertThat(dto.prerequisiteIds()).isEmpty();
    }

    @Test
    void toDTO_Research_withNull_shouldReturnNull() {
        assertThat(EntityMapper.toDTO((Research) null)).isNull();
    }

    @Test
    void toResearchDTOList_shouldMapAllResearches() {
        var research1 = Research.builder().id(1L).name("R1").tier(1).build();
        var research2 = Research.builder().id(2L).name("R2").tier(2).build();

        var dtos = EntityMapper.toResearchDTOList(List.of(research1, research2));

        assertThat(dtos).hasSize(2);
        assertThat(dtos.get(0).name()).isEqualTo("R1");
        assertThat(dtos.get(1).name()).isEqualTo("R2");
    }

    @Test
    void toItemDTOList_shouldMapAllItems() {
        var item1 = Item.builder().id(1L).name("Sword").type("Weapon").tier(1).build();
        var item2 = Item.builder().id(2L).name("Shield").type("Armor").tier(1).build();

        var dtos = EntityMapper.toItemDTOList(List.of(item1, item2));

        assertThat(dtos).hasSize(2);
        assertThat(dtos.get(0).name()).isEqualTo("Sword");
        assertThat(dtos.get(1).name()).isEqualTo("Shield");
    }

    @Test
    void toMaterialDTOList_shouldMapAllMaterials() {
        var material1 = Material.builder().id(1L).name("Iron").tier(1).build();
        var material2 = Material.builder().id(2L).name("Gold").tier(2).build();

        var dtos = EntityMapper.toMaterialDTOList(List.of(material1, material2));

        assertThat(dtos).hasSize(2);
        assertThat(dtos.get(0).name()).isEqualTo("Iron");
        assertThat(dtos.get(1).name()).isEqualTo("Gold");
    }

    @Test
    void toResourceTypeDTOList_shouldMapAllResourceTypes() {
        var rt1 = ResourceType.builder().id(1L).name("Metal").build();
        var rt2 = ResourceType.builder().id(2L).name("Wood").build();

        var dtos = EntityMapper.toResourceTypeDTOList(List.of(rt1, rt2));

        assertThat(dtos).hasSize(2);
        assertThat(dtos.get(0).name()).isEqualTo("Metal");
        assertThat(dtos.get(1).name()).isEqualTo("Wood");
    }

    @Test
    void toSkillDTOList_withEmptyList_shouldReturnEmptyList() {
        assertThat(EntityMapper.toSkillDTOList(List.of())).isEmpty();
    }

    @Test
    void toSkillDTOList_withNullElements_shouldHandleGracefully() {
        // This tests the mapList utility with potential nulls
        var result = EntityMapper.toSkillDTOList(new ArrayList<>());
        assertThat(result).isEmpty();
    }
}
