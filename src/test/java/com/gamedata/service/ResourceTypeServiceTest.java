package com.gamedata.service;

import com.gamedata.domain.dto.ResourceTypeDTO;
import com.gamedata.domain.entity.Material;
import com.gamedata.domain.entity.ResourceType;
import com.gamedata.persistence.repository.ResourceTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResourceTypeServiceTest {

    @Mock private ResourceTypeRepository resourceTypeRepository;
    @Mock private VersionContextService versionContext;

    private ResourceTypeService resourceTypeService;

    @BeforeEach
    void setUp() {
        lenient().when(versionContext.getActiveVersionId()).thenReturn(1L);
        resourceTypeService = new ResourceTypeService(resourceTypeRepository, versionContext);
    }

    @Test
    void create_shouldSaveAndReturnResourceType() {
        var inputDto = new ResourceTypeDTO(null, "METAL", "Metal", "A metal resource", 100.0, 50.0, 0.1, 0.01, 0);
        var savedResourceType = ResourceType.builder()
                .id(1L)
                .name("Metal")
                .description("A metal resource")
                .durability(100.0)
                .weight(50.0)
                .inflammability(0.1)
                .decayRate(0.01)
                .build();

        when(resourceTypeRepository.save(any(ResourceType.class))).thenReturn(savedResourceType);

        var result = resourceTypeService.create(inputDto);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("Metal");
        assertThat(result.durability()).isEqualTo(100.0);
        verify(resourceTypeRepository).save(any(ResourceType.class));
    }

    @Test
    void create_withEmptyName_shouldThrowException() {
        var inputDto = new ResourceTypeDTO(null, "METAL", "", "Desc", 100.0, 50.0, 0.1, 0.01, 0);

        assertThatThrownBy(() -> resourceTypeService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Resource type name cannot be empty");
    }

    @Test
    void create_withNullName_shouldThrowException() {
        var inputDto = new ResourceTypeDTO(null, "METAL", null, "Desc", 100.0, 50.0, 0.1, 0.01, 0);

        assertThatThrownBy(() -> resourceTypeService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Resource type name cannot be empty");
    }

    @Test
    void update_shouldUpdateAndReturnResourceType() {
        var inputDto = new ResourceTypeDTO(1L, "METAL", "Updated Metal", "Updated desc", 90.0, 45.0, 0.2, 0.02, 0);
        var existingResourceType = ResourceType.builder()
                .id(1L)
                .name("Metal")
                .description("Old desc")
                .durability(100.0)
                .weight(50.0)
                .inflammability(0.1)
                .decayRate(0.01)
                .build();

        when(resourceTypeRepository.findByIdWithMaterials(1L)).thenReturn(Optional.of(existingResourceType));
        when(resourceTypeRepository.save(any(ResourceType.class))).thenReturn(existingResourceType);

        var result = resourceTypeService.update(inputDto);

        assertThat(result.name()).isEqualTo("Updated Metal");
        assertThat(result.description()).isEqualTo("Updated desc");
        assertThat(result.durability()).isEqualTo(90.0);
    }

    @Test
    void update_withNonExistentId_shouldThrowException() {
        var inputDto = new ResourceTypeDTO(999L, "METAL", "Metal", "Desc", 100.0, 50.0, 0.1, 0.01, 0);

        when(resourceTypeRepository.findByIdWithMaterials(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> resourceTypeService.update(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Resource type not found");
    }

    @Test
    void delete_shouldDetachMaterialsAndDelete() {
        var resourceType = ResourceType.builder().id(1L).name("Metal").build();
        var material = Material.builder().id(1L).name("Iron").build();
        resourceType.addMaterial(material);
        when(resourceTypeRepository.findByIdWithMaterials(1L)).thenReturn(Optional.of(resourceType));

        resourceTypeService.delete(1L);

        assertThat(material.getResourceType()).isNull();
        verify(resourceTypeRepository).delete(resourceType);
    }

    @Test
    void findById_shouldReturnResourceType() {
        var resourceType = ResourceType.builder()
                .id(1L)
                .name("Metal")
                .description("A metal")
                .build();

        when(resourceTypeRepository.findByIdWithMaterials(1L)).thenReturn(Optional.of(resourceType));

        var result = resourceTypeService.findById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().name()).isEqualTo("Metal");
    }

    @Test
    void findById_withNonExistentId_shouldReturnEmpty() {
        when(resourceTypeRepository.findByIdWithMaterials(999L)).thenReturn(Optional.empty());

        var result = resourceTypeService.findById(999L);

        assertThat(result).isEmpty();
    }

    @Test
    void findAll_shouldReturnAllResourceTypes() {
        var rt1 = ResourceType.builder().id(1L).name("Metal").build();
        var rt2 = ResourceType.builder().id(2L).name("Wood").build();

        when(resourceTypeRepository.findAllWithMaterials(1L)).thenReturn(List.of(rt1, rt2));

        var result = resourceTypeService.findAll();

        assertThat(result).hasSize(2);
    }

    @Test
    void search_shouldReturnMatchingResourceTypes() {
        var rt = ResourceType.builder().id(1L).name("Metal").build();

        when(resourceTypeRepository.findByVersionIdAndNameContainingIgnoreCase(1L, "Met")).thenReturn(List.of(rt));

        var result = resourceTypeService.search("Met");

        assertThat(result).hasSize(1);
    }

    @Test
    void create_withAllProperties_shouldSetAllProperties() {
        var inputDto = new ResourceTypeDTO(null, "METAL", "Metal", "Description", 100.0, 50.0, 0.1, 0.01, 0);
        var savedResourceType = ResourceType.builder()
                .id(1L)
                .name("Metal")
                .description("Description")
                .durability(100.0)
                .weight(50.0)
                .inflammability(0.1)
                .decayRate(0.01)
                .build();

        when(resourceTypeRepository.save(any(ResourceType.class))).thenReturn(savedResourceType);

        var result = resourceTypeService.create(inputDto);

        assertThat(result.name()).isEqualTo("Metal");
        assertThat(result.description()).isEqualTo("Description");
        assertThat(result.durability()).isEqualTo(100.0);
        assertThat(result.weight()).isEqualTo(50.0);
        assertThat(result.inflammability()).isEqualTo(0.1);
        assertThat(result.decayRate()).isEqualTo(0.01);
    }

    @Test
    void findAll_shouldReturnResourceTypesWithMaterialCount() {
        var material = Material.builder().id(1L).name("Iron").build();
        var rt = ResourceType.builder()
                .id(1L)
                .name("Metal")
                .materials(List.of(material))
                .build();

        when(resourceTypeRepository.findAllWithMaterials(1L)).thenReturn(List.of(rt));

        var result = resourceTypeService.findAll();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().materialCount()).isEqualTo(1);
    }
}
