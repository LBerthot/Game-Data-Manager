package com.gamedata.service;

import com.gamedata.domain.dto.MaterialDTO;
import com.gamedata.domain.entity.Material;
import com.gamedata.domain.entity.ResourceType;
import com.gamedata.domain.mapper.EntityMapper;
import com.gamedata.persistence.repository.MaterialRepository;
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
public class MaterialService {
    private final MaterialRepository materialRepository;
    private final ResourceTypeRepository resourceTypeRepository;

    @Transactional
    public MaterialDTO create(MaterialDTO dto) {
        log.info("Creating material: {}", dto.name());
        validateMaterial(dto);

        var material = Material.builder()
                .code(dto.code())
                .name(dto.name())
                .tier(dto.tier())
                .resourceType(resolveResourceType(dto.resourceTypeId()))
                .build();
        
        Material saved = materialRepository.save(material);
        return EntityMapper.toDTO(materialRepository.findByIdWithResourceType(saved.getId()).orElse(saved));
    }

    @Transactional
    public MaterialDTO update(MaterialDTO dto) {
        log.info("Updating material: {}", dto.id());
        validateMaterial(dto);

        var material = materialRepository.findById(dto.id()).orElseThrow(() -> new IllegalArgumentException("Material not found: ".concat(dto.id().toString())));

        material.setCode(dto.code());
        material.setName(dto.name());
        material.setTier(dto.tier());
        material.setResourceType(resolveResourceType(dto.resourceTypeId()));

        var updated = materialRepository.save(material);
        return EntityMapper.toDTO(materialRepository.findByIdWithResourceType(updated.getId()).orElse(updated));
    }

    private ResourceType resolveResourceType(Long resourceTypeId) {
        if (resourceTypeId == null) return null;
        return resourceTypeRepository.findById(resourceTypeId).orElseThrow(() -> new IllegalArgumentException("Resource type not found: ".concat(resourceTypeId.toString())));
    }

    @Transactional
    public void delete(Long id) {
        log.info("Deleting material: {}", id);
        materialRepository.deleteById(id);
    }

    public Optional<MaterialDTO> findById(Long id) {
        return materialRepository.findByIdWithResourceType(id).map(EntityMapper::toDTO);
    }

    public List<MaterialDTO> findAll() {
        return EntityMapper.toMaterialDTOList(materialRepository.findAllWithResourceType());
    }

    public List<MaterialDTO> findByTier(Integer tier) {
        return EntityMapper.toMaterialDTOList(materialRepository.findByTierOrderByName(tier));
    }

    public List<MaterialDTO> findByResourceType(Long resourceTypeId) {
        return EntityMapper.toMaterialDTOList(materialRepository.findByResourceTypeIdOrderByName(resourceTypeId));
    }

    public List<MaterialDTO> search(String searchTerm) {
        return EntityMapper.toMaterialDTOList(materialRepository.findByNameContainingIgnoreCase(searchTerm));
    }

    public boolean existsByCode(String code) {
        return materialRepository.existsByCode(code);
    }

    public boolean existsByCode(String code, Long excludeId) {
        return materialRepository.findByCode(code)
                .map(m -> !m.getId().equals(excludeId))
                .orElse(false);
    }

    private void validateMaterial(MaterialDTO dto) {
        if (dto.code() == null || dto.code().isBlank()) {
            throw new IllegalArgumentException("Material code cannot be empty");
        }
        if (dto.name() == null || dto.name().isBlank()) {
            throw new IllegalArgumentException("Material name cannot be empty");
        }
        if (dto.tier() == null || dto.tier() < 1 || dto.tier() > 6) {
            throw new IllegalArgumentException("Material tier must be between 1 and 6");
        }
    }
}
