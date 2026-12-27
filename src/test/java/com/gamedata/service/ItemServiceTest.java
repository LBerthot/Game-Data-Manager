package com.gamedata.service;

import com.gamedata.domain.dto.ItemDTO;
import com.gamedata.domain.entity.Item;
import com.gamedata.domain.entity.Material;
import com.gamedata.domain.entity.Research;
import com.gamedata.persistence.repository.ItemRepository;
import com.gamedata.persistence.repository.MaterialRepository;
import com.gamedata.persistence.repository.ResearchRepository;
import com.gamedata.persistence.repository.ResourceTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ItemServiceTest {

    @Mock private ItemRepository itemRepository;
    @Mock private MaterialRepository materialRepository;
    @Mock private ResourceTypeRepository resourceTypeRepository;
    @Mock private ResearchRepository researchRepository;
    @Mock private VersionContextService versionContext;

    private ItemService itemService;

    @BeforeEach
    void setUp() {
        lenient().when(versionContext.getActiveVersionId()).thenReturn(1L);
        itemService = new ItemService(itemRepository, materialRepository, resourceTypeRepository, researchRepository, versionContext);
    }

    @Test
    void create_shouldSaveAndReturnItem() {
        var inputDto = new ItemDTO(null, "SWORD", "Sword", "Weapon", 1, "A sharp sword", Set.of(), List.of(), Set.of(), List.of(), null, null);
        var savedItem = Item.builder().id(1L).name("Sword").type("Weapon").tier(1).description("A sharp sword").build();

        when(itemRepository.save(any(Item.class))).thenReturn(savedItem);
        when(itemRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(savedItem));

        var result = itemService.create(inputDto);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("Sword");
        assertThat(result.type()).isEqualTo("Weapon");
        verify(itemRepository).save(any(Item.class));
        verify(versionContext).stampNew(any(Item.class));
    }

    @Test
    void create_withEmptyName_shouldThrowException() {
        var inputDto = new ItemDTO(null, "SWORD", "", "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, null);

        assertThatThrownBy(() -> itemService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Item name cannot be empty");
    }

    @Test
    void create_withNullName_shouldThrowException() {
        var inputDto = new ItemDTO(null, "SWORD", null, "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, null);

        assertThatThrownBy(() -> itemService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Item name cannot be empty");
    }

    @Test
    void create_withEmptyType_shouldThrowException() {
        var inputDto = new ItemDTO(null, "SWORD", "Sword", "", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, null);

        assertThatThrownBy(() -> itemService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Item type cannot be empty");
    }

    @Test
    void create_withZeroTier_shouldThrowException() {
        var inputDto = new ItemDTO(null, "SWORD", "Sword", "Weapon", 0, "", Set.of(), List.of(), Set.of(), List.of(), null, null);

        assertThatThrownBy(() -> itemService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Item tier must be between 1 and 6");
    }

    @Test
    void create_withTierTooHigh_shouldThrowException() {
        var inputDto = new ItemDTO(null, "SWORD", "Sword", "Weapon", 7, "", Set.of(), List.of(), Set.of(), List.of(), null, null);

        assertThatThrownBy(() -> itemService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Item tier must be between 1 and 6");
    }

    @Test
    void update_shouldUpdateAndReturnItem() {
        var inputDto = new ItemDTO(1L, "SWORD", "Updated Sword", "Weapon", 2, "Updated", Set.of(), List.of(), Set.of(), List.of(), null, null);
        var existingItem = Item.builder().id(1L).name("Sword").type("Weapon").tier(1).description("Old").build();

        when(itemRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(existingItem));
        when(itemRepository.save(any(Item.class))).thenReturn(existingItem);
        when(itemRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(existingItem));

        var result = itemService.update(inputDto);

        assertThat(result.name()).isEqualTo("Updated Sword");
        assertThat(result.tier()).isEqualTo(2);
    }

    @Test
    void update_shouldPreserveProvenanceAndFlagCopiedRow() {
        var inputDto = new ItemDTO(1L, "SWORD", "Updated Sword", "Weapon", 2, "Updated", Set.of(), List.of(), Set.of(), List.of(), null, null);
        var existingItem = Item.builder().id(1L).name("Sword").type("Weapon").tier(1).description("Old").build();
        existingItem.setOriginId(42L);
        existingItem.setOriginVersionId(7L);

        when(itemRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(existingItem));
        when(itemRepository.save(any(Item.class))).thenReturn(existingItem);

        itemService.update(inputDto);

        assertThat(existingItem.getOriginId()).isEqualTo(42L);
        assertThat(existingItem.getOriginVersionId()).isEqualTo(7L);
        assertThat(existingItem.isModifiedSinceParent()).isTrue();
    }

    @Test
    void update_withNonExistentId_shouldThrowException() {
        var inputDto = new ItemDTO(999L, "SWORD", "Sword", "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, null);

        when(itemRepository.findByIdWithRelations(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> itemService.update(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Item not found");
    }

    @Test
    void delete_shouldCallRepository() {
        itemService.delete(1L);
        verify(itemRepository).deleteById(1L);
    }

    @Test
    void findById_shouldReturnItem() {
        var item = Item.builder().id(1L).name("Sword").type("Weapon").tier(1).build();

        when(itemRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(item));

        var result = itemService.findById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().name()).isEqualTo("Sword");
    }

    @Test
    void findById_withNonExistentId_shouldReturnEmpty() {
        when(itemRepository.findByIdWithRelations(999L)).thenReturn(Optional.empty());

        var result = itemService.findById(999L);

        assertThat(result).isEmpty();
    }

    @Test
    void findAll_shouldReturnAllItems() {
        var item1 = Item.builder().id(1L).name("Sword").type("Weapon").tier(1).build();
        var item2 = Item.builder().id(2L).name("Shield").type("Armor").tier(1).build();

        when(itemRepository.findAllWithRelations(1L)).thenReturn(List.of(item1, item2));

        var result = itemService.findAll();

        assertThat(result).hasSize(2);
    }

    @Test
    void findByTier_shouldReturnItemsOfTier() {
        var item = Item.builder().id(1L).name("Sword").type("Weapon").tier(2).build();

        when(itemRepository.findByVersionIdAndTierOrderByName(1L, 2)).thenReturn(List.of(item));

        var result = itemService.findByTier(2);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().tier()).isEqualTo(2);
    }

    @Test
    void findByType_shouldReturnItemsOfType() {
        var item = Item.builder().id(1L).name("Sword").type("Weapon").tier(1).build();

        when(itemRepository.findByVersionIdAndTypeOrderByTierAscNameAsc(1L, "Weapon")).thenReturn(List.of(item));

        var result = itemService.findByType("Weapon");

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().type()).isEqualTo("Weapon");
    }

    @Test
    void findByResearch_shouldReturnItemsForResearch() {
        var item = Item.builder().id(1L).name("Sword").type("Weapon").tier(1).build();

        when(itemRepository.findByVersionIdAndResearchIdOrderByName(1L, 1L)).thenReturn(List.of(item));

        var result = itemService.findByResearch(1L);

        assertThat(result).hasSize(1);
    }

    @Test
    void search_shouldReturnMatchingItems() {
        var item = Item.builder().id(1L).name("Sword").type("Weapon").tier(1).build();

        when(itemRepository.findByVersionIdAndNameContainingIgnoreCase(1L, "Swo")).thenReturn(List.of(item));

        var result = itemService.search("Swo");

        assertThat(result).hasSize(1);
    }

    @Test
    void getAllTypes_shouldReturnAllTypes() {
        when(itemRepository.findAllTypes(1L)).thenReturn(List.of("Weapon", "Armor", "Tool"));

        var result = itemService.getAllTypes();

        assertThat(result).containsExactly("Weapon", "Armor", "Tool");
    }

    @Test
    void findItemsWithoutResearch_shouldReturnOrphanItems() {
        var item = Item.builder().id(1L).name("Orphan").type("Misc").tier(1).build();

        when(itemRepository.findItemsWithoutResearch(1L)).thenReturn(List.of(item));

        var result = itemService.findItemsWithoutResearch();

        assertThat(result).hasSize(1);
    }

    @Test
    void create_withMaterials_shouldResolveMaterials() {
        var material = Material.builder().id(1L).name("Iron").tier(1).build();
        var inputDto = new ItemDTO(null, "SWORD", "Sword", "Weapon", 1, "", Set.of(1L), List.of("Iron"), Set.of(), List.of(), null, null);
        var savedItem = Item.builder().id(1L).name("Sword").type("Weapon").tier(1).materials(Set.of(material)).build();

        when(materialRepository.findAllById(Set.of(1L))).thenReturn(List.of(material));
        when(itemRepository.save(any(Item.class))).thenReturn(savedItem);
        when(itemRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(savedItem));

        var result = itemService.create(inputDto);

        assertThat(result.materialIds()).contains(1L);
    }

    @Test
    void create_withResearch_shouldResolveResearch() {
        var research = Research.builder().id(1L).name("Combat").tier(1).build();
        var inputDto = new ItemDTO(null, "SWORD", "Sword", "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), 1L, "Combat");
        var savedItem = Item.builder().id(1L).name("Sword").type("Weapon").tier(1).research(research).build();

        when(researchRepository.findById(1L)).thenReturn(Optional.of(research));
        when(itemRepository.save(any(Item.class))).thenReturn(savedItem);
        when(itemRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(savedItem));

        var result = itemService.create(inputDto);

        assertThat(result.researchId()).isEqualTo(1L);
    }

    @Test
    void create_withNonExistentMaterial_shouldThrowException() {
        var inputDto = new ItemDTO(null, "SWORD", "Sword", "Weapon", 1, "", Set.of(999L), List.of(), Set.of(), List.of(), null, null);

        when(materialRepository.findAllById(Set.of(999L))).thenReturn(List.of());

        assertThatThrownBy(() -> itemService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Material not found");
    }

    @Test
    void create_withNonExistentResourceType_shouldThrowException() {
        var inputDto = new ItemDTO(null, "SWORD", "Sword", "Weapon", 1, "", Set.of(), List.of(), Set.of(999L), List.of(), null, null);

        when(resourceTypeRepository.findAllById(Set.of(999L))).thenReturn(List.of());

        assertThatThrownBy(() -> itemService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ResourceType not found");
    }

    @Test
    void create_withNonExistentResearch_shouldThrowException() {
        var inputDto = new ItemDTO(null, "SWORD", "Sword", "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), 999L, null);

        when(researchRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> itemService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Research not found");
    }

    // --- editability guard wiring ---

    @Test
    void create_withReadOnlyVersion_shouldBeBlockedByGuard() {
        var inputDto = new ItemDTO(null, "SWORD", "Sword", "Weapon", 1, "Desc", Set.of(), List.of(), Set.of(), List.of(), null, null);
        doThrow(new IllegalStateException("read-only")).when(versionContext).assertActiveVersionEditable();

        assertThatThrownBy(() -> itemService.create(inputDto))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("read-only");
    }

    @Test
    void update_withReadOnlyVersion_shouldBeBlockedByGuard() {
        var inputDto = new ItemDTO(1L, "SWORD", "Sword", "Weapon", 1, "Desc", Set.of(), List.of(), Set.of(), List.of(), null, null);
        doThrow(new IllegalStateException("read-only")).when(versionContext).assertActiveVersionEditable();

        assertThatThrownBy(() -> itemService.update(inputDto))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("read-only");
    }

    @Test
    void delete_withReadOnlyVersion_shouldBeBlockedByGuard() {
        doThrow(new IllegalStateException("read-only")).when(versionContext).assertActiveVersionEditable();

        assertThatThrownBy(() -> itemService.delete(1L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("read-only");
    }
}
