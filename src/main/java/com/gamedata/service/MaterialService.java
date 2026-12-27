package com.gamedata.service;

import com.gamedata.domain.DomainRules;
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
    private final VersionContextService versionContext;

    @Transactional
    public MaterialDTO create(MaterialDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Creating material: {}", dto.name());
        validateMaterial(dto);
        validateCodeUnique(dto.code(), null);

        var material = Material.builder()
                .code(dto.code())
                .name(dto.name())
                .tier(dto.tier())
                .resourceType(resolveResourceType(dto.resourceTypeId()))
                .build();

        versionContext.stampNew(material);
        Material saved = materialRepository.save(material);
        return EntityMapper.toDTO(materialRepository.findByIdWithResourceType(saved.getId()).orElse(saved));
    }

    @Transactional
    public MaterialDTO update(MaterialDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Updating material: {}", dto.id());
        validateMaterial(dto);
        validateCodeUnique(dto.code(), dto.id());

        var material = materialRepository.findByIdWithResourceType(dto.id()).orElseThrow(() -> new IllegalArgumentException("Material not found: %d".formatted(dto.id())));

        material.setCode(dto.code());
        material.setName(dto.name());
        material.setTier(dto.tier());
        material.setResourceType(resolveResourceType(dto.resourceTypeId()));
        material.markModifiedSinceParent();

        return EntityMapper.toDTO(materialRepository.save(material));
    }

    private ResourceType resolveResourceType(Long resourceTypeId) {
        if (resourceTypeId == null) return null;
        return resourceTypeRepository.findById(resourceTypeId).orElseThrow(() -> new IllegalArgumentException("Resource type not found: %d".formatted(resourceTypeId)));
    }

    @Transactional
    public void delete(Long id) {
        versionContext.assertActiveVersionEditable();
        log.info("Deleting material: {}", id);
        materialRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Optional<MaterialDTO> findById(Long id) {
        return materialRepository.findByIdWithResourceType(id).map(EntityMapper::toDTO);
    }

    @Transactional(readOnly = true)
    public List<MaterialDTO> findAll() {
        return EntityMapper.toMaterialDTOList(materialRepository.findAllWithResourceType(versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public List<MaterialDTO> findByTier(Integer tier) {
        return EntityMapper.toMaterialDTOList(materialRepository.findByVersionIdAndTierOrderByName(versionContext.getActiveVersionId(), tier));
    }

    @Transactional(readOnly = true)
    public List<MaterialDTO> findByResourceType(Long resourceTypeId) {
        return EntityMapper.toMaterialDTOList(materialRepository.findByVersionIdAndResourceTypeIdOrderByName(versionContext.getActiveVersionId(), resourceTypeId));
    }

    @Transactional(readOnly = true)
    public List<MaterialDTO> search(String searchTerm) {
        return EntityMapper.toMaterialDTOList(materialRepository.findByVersionIdAndNameContainingIgnoreCase(versionContext.getActiveVersionId(), searchTerm));
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code) {
        return materialRepository.existsByCodeAndVersionId(code, versionContext.getActiveVersionId());
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code, Long excludeId) {
        return materialRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId())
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
        if (dto.tier() == null || dto.tier() < DomainRules.MIN_TIER || dto.tier() > DomainRules.MAX_TIER) {
            throw new IllegalArgumentException("Material tier must be between %d and %d".formatted(DomainRules.MIN_TIER, DomainRules.MAX_TIER));
        }
    }

    private void validateCodeUnique(String code, Long currentId) {
        materialRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId()).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new IllegalArgumentException("Material code '%s' already exists".formatted(code));
            }
        });
    }
}
