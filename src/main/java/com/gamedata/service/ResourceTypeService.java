package com.gamedata.service;

import com.gamedata.domain.dto.ResourceTypeDTO;
import com.gamedata.domain.entity.ResourceType;
import com.gamedata.domain.mapper.EntityMapper;
import com.gamedata.persistence.repository.ResourceTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResourceTypeService {
    private final ResourceTypeRepository resourceTypeRepository;
    private final VersionContextService versionContext;

    @Transactional
    public ResourceTypeDTO create(ResourceTypeDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Creating resource type: {}", dto.name());
        validateResourceType(dto);
        validateCodeUnique(dto.code(), null);

        var resourceType = ResourceType.builder()
                .code(dto.code())
                .name(dto.name())
                .description(dto.description())
                .durability(dto.durability())
                .weight(dto.weight())
                .inflammability(dto.inflammability())
                .decayRate(dto.decayRate())
                .build();

        versionContext.stampNew(resourceType);
        return EntityMapper.toDTO(resourceTypeRepository.save(resourceType));
    }

    @Transactional
    public ResourceTypeDTO update(ResourceTypeDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Updating resource type: {}", dto.id());
        validateResourceType(dto);
        validateCodeUnique(dto.code(), dto.id());

        var resourceType = resourceTypeRepository.findByIdWithMaterials(dto.id()).orElseThrow(() -> new IllegalArgumentException("Resource type not found: %d".formatted(dto.id())));

        resourceType.setCode(dto.code());
        resourceType.setName(dto.name());
        resourceType.setDescription(dto.description());
        resourceType.setDurability(dto.durability());
        resourceType.setWeight(dto.weight());
        resourceType.setInflammability(dto.inflammability());
        resourceType.setDecayRate(dto.decayRate());
        resourceType.markModifiedSinceParent();

        return EntityMapper.toDTO(resourceTypeRepository.save(resourceType));
    }

    @Transactional
    public void delete(Long id) {
        versionContext.assertActiveVersionEditable();
        log.info("Deleting resource type: {}", id);
        var resourceType = resourceTypeRepository.findByIdWithMaterials(id).orElseThrow(() -> new IllegalArgumentException("Resource type not found: %d".formatted(id)));

        // Unlink materials instead of cascading the delete into them.
        resourceType.getMaterials().forEach(material -> material.setResourceType(null));

        resourceTypeRepository.delete(resourceType);
    }

    @Transactional(readOnly = true)
    public Optional<ResourceTypeDTO> findById(Long id) {
        return resourceTypeRepository.findByIdWithMaterials(id).map(EntityMapper::toDTO);
    }

    @Transactional(readOnly = true)
    public List<ResourceTypeDTO> findAll() {
        return EntityMapper.toResourceTypeDTOList(resourceTypeRepository.findAllWithMaterials(versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public List<ResourceTypeDTO> search(String searchTerm) {
        return EntityMapper.toResourceTypeDTOList(resourceTypeRepository.findByVersionIdAndNameContainingIgnoreCase(versionContext.getActiveVersionId(), searchTerm));
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code) {
        return resourceTypeRepository.existsByCodeAndVersionId(code, versionContext.getActiveVersionId());
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code, Long excludeId) {
        return resourceTypeRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId())
                .map(rt -> !rt.getId().equals(excludeId))
                .orElse(false);
    }

    private void validateResourceType(ResourceTypeDTO dto) {
        if (dto.code() == null || dto.code().isBlank()) {
            throw new IllegalArgumentException("Resource type code cannot be empty");
        }
        if (dto.name() == null || dto.name().isBlank()) {
            throw new IllegalArgumentException("Resource type name cannot be empty");
        }
    }

    private void validateCodeUnique(String code, Long currentId) {
        resourceTypeRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId()).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new IllegalArgumentException("Resource type code '%s' already exists".formatted(code));
            }
        });
    }
}
