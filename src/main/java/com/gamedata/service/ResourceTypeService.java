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

    @Transactional
    public ResourceTypeDTO create(ResourceTypeDTO dto) {
        log.info("Creating resource type: {}", dto.name());
        validateResourceType(dto);

        var resourceType = ResourceType.builder()
                .code(dto.code())
                .name(dto.name())
                .description(dto.description())
                .durability(dto.durability())
                .weight(dto.weight())
                .inflammability(dto.inflammability())
                .decayRate(dto.decayRate())
                .build();

        return EntityMapper.toDTO(resourceTypeRepository.save(resourceType));
    }

    @Transactional
    public ResourceTypeDTO update(ResourceTypeDTO dto) {
        log.info("Updating resource type: {}", dto.id());
        validateResourceType(dto);

        var resourceType = resourceTypeRepository.findById(dto.id()).orElseThrow(() -> new IllegalArgumentException("Resource type not found: ".concat(dto.id().toString())));

        resourceType.setCode(dto.code());
        resourceType.setName(dto.name());
        resourceType.setDescription(dto.description());
        resourceType.setDurability(dto.durability());
        resourceType.setWeight(dto.weight());
        resourceType.setInflammability(dto.inflammability());
        resourceType.setDecayRate(dto.decayRate());

        return EntityMapper.toDTO(resourceTypeRepository.save(resourceType));
    }

    @Transactional
    public void delete(Long id) {
        log.info("Deleting resource type: {}", id);
        resourceTypeRepository.deleteById(id);
    }

    public Optional<ResourceTypeDTO> findById(Long id) {
        return resourceTypeRepository.findById(id).map(EntityMapper::toDTO);
    }

    public List<ResourceTypeDTO> findAll() {
        return EntityMapper.toResourceTypeDTOList(resourceTypeRepository.findAllWithMaterials());
    }

    public List<ResourceTypeDTO> search(String searchTerm) {
        return EntityMapper.toResourceTypeDTOList(resourceTypeRepository.findByNameContainingIgnoreCase(searchTerm));
    }

    public boolean existsByCode(String code) {
        return resourceTypeRepository.existsByCode(code);
    }

    public boolean existsByCode(String code, Long excludeId) {
        return resourceTypeRepository.findByCode(code)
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
}
