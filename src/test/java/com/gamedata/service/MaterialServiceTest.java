package com.gamedata.service;

import com.gamedata.domain.dto.MaterialDTO;
import com.gamedata.domain.entity.Material;
import com.gamedata.domain.entity.ResourceType;
import com.gamedata.persistence.repository.MaterialRepository;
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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaterialServiceTest {

    @Mock
    private MaterialRepository materialRepository;

    @Mock
    private ResourceTypeRepository resourceTypeRepository;

    @Mock
    private VersionContextService versionContext;

    private MaterialService materialService;

    @BeforeEach
    void setUp() {
        lenient().when(versionContext.getActiveVersionId()).thenReturn(1L);
        materialService = new MaterialService(materialRepository, resourceTypeRepository, versionContext);
    }

    @Test
    void create_shouldSaveAndReturnMaterial() {
        MaterialDTO inputDto = new MaterialDTO(null, "IRON", "Iron", 2, null, "");
        Material savedMaterial = new Material("Iron", 2);
        savedMaterial.setId(1L);

        when(materialRepository.save(any(Material.class))).thenReturn(savedMaterial);
        when(materialRepository.findByIdWithResourceType(1L)).thenReturn(Optional.of(savedMaterial));

        MaterialDTO result = materialService.create(inputDto);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("Iron");
        assertThat(result.tier()).isEqualTo(2);
    }

    @Test
    void create_withResourceType_shouldLinkResourceType() {
        ResourceType resourceType = new ResourceType("Metal");
        resourceType.setId(1L);

        MaterialDTO inputDto = new MaterialDTO(null, "IRON", "Iron", 2, 1L, "Metal");
        Material savedMaterial = new Material("Iron", 2);
        savedMaterial.setId(1L);
        savedMaterial.setResourceType(resourceType);

        when(resourceTypeRepository.findById(1L)).thenReturn(Optional.of(resourceType));
        when(materialRepository.save(any(Material.class))).thenReturn(savedMaterial);
        when(materialRepository.findByIdWithResourceType(1L)).thenReturn(Optional.of(savedMaterial));

        MaterialDTO result = materialService.create(inputDto);

        assertThat(result.resourceTypeId()).isEqualTo(1L);
        assertThat(result.resourceTypeName()).isEqualTo("Metal");
    }

    @Test
    void create_withInvalidTier_shouldThrowException() {
        MaterialDTO inputDto = new MaterialDTO(null, "IRON", "Iron", 7, null, "");

        assertThatThrownBy(() -> materialService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tier must be between 1 and 6");
    }

    @Test
    void create_withZeroTier_shouldThrowException() {
        MaterialDTO inputDto = new MaterialDTO(null, "IRON", "Iron", 0, null, "");

        assertThatThrownBy(() -> materialService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tier must be between 1 and 6");
    }

    @Test
    void create_withEmptyName_shouldThrowException() {
        MaterialDTO inputDto = new MaterialDTO(null, "IRON", "", 1, null, "");

        assertThatThrownBy(() -> materialService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name cannot be empty");
    }

    @Test
    void update_shouldUpdateAndReturnMaterial() {
        MaterialDTO inputDto = new MaterialDTO(1L, "IRON", "Updated Iron", 3, null, "");
        Material existingMaterial = new Material("Iron", 2);
        existingMaterial.setId(1L);

        when(materialRepository.save(any(Material.class))).thenReturn(existingMaterial);
        when(materialRepository.findByIdWithResourceType(1L)).thenReturn(Optional.of(existingMaterial));

        MaterialDTO result = materialService.update(inputDto);

        assertThat(result.name()).isEqualTo("Updated Iron");
        assertThat(result.tier()).isEqualTo(3);
    }

    @Test
    void findByTier_shouldReturnMaterialsOfTier() {
        Material material1 = new Material("Iron", 2);
        material1.setId(1L);
        Material material2 = new Material("Steel", 2);
        material2.setId(2L);

        when(materialRepository.findByVersionIdAndTierOrderByName(1L, 2)).thenReturn(List.of(material1, material2));

        List<MaterialDTO> result = materialService.findByTier(2);

        assertThat(result)
                .hasSize(2)
                .allMatch(m -> m.tier() == 2);
    }

    @Test
    void findByResourceType_shouldReturnMaterialsOfResourceType() {
        ResourceType resourceType = new ResourceType("Metal");
        resourceType.setId(1L);

        Material material = new Material("Iron", 2);
        material.setId(1L);
        material.setResourceType(resourceType);

        when(materialRepository.findByVersionIdAndResourceTypeIdOrderByName(1L, 1L)).thenReturn(List.of(material));

        List<MaterialDTO> result = materialService.findByResourceType(1L);

        assertThat(result)
                .hasSize(1)
                .allSatisfy(m -> assertThat(m.resourceTypeId()).isEqualTo(1L));
    }
}
