package com.gamedata.service;

import com.gamedata.domain.DomainRules;
import com.gamedata.domain.dto.ItemDTO;
import com.gamedata.domain.entity.Item;
import com.gamedata.domain.entity.Material;
import com.gamedata.domain.entity.Research;
import com.gamedata.domain.entity.ResourceType;
import com.gamedata.domain.mapper.EntityMapper;
import com.gamedata.persistence.repository.ItemRepository;
import com.gamedata.persistence.repository.MaterialRepository;
import com.gamedata.persistence.repository.ResearchRepository;
import com.gamedata.persistence.repository.ResourceTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ItemService {
    private final ItemRepository itemRepository;
    private final MaterialRepository materialRepository;
    private final ResourceTypeRepository resourceTypeRepository;
    private final ResearchRepository researchRepository;
    private final VersionContextService versionContext;

    @Transactional
    public ItemDTO create(ItemDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Creating item: {}", dto.name());
        validateItem(dto);
        validateCodeUnique(dto.code(), null);

        var item = Item.builder()
                .code(dto.code())
                .name(dto.name())
                .type(dto.type())
                .tier(dto.tier())
                .description(dto.description())
                .materials(resolveMaterials(dto.materialIds()))
                .resourceTypes(resolveResourceTypes(dto.resourceTypeIds()))
                .research(resolveResearch(dto.researchId()))
                .build();

        versionContext.stampNew(item);
        var saved = itemRepository.save(item);
        return EntityMapper.toDTO(itemRepository.findByIdWithRelations(saved.getId()).orElse(saved));
    }

    @Transactional
    public ItemDTO update(ItemDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Updating item: {}", dto.id());
        validateItem(dto);
        validateCodeUnique(dto.code(), dto.id());

        var item = itemRepository.findByIdWithRelations(dto.id()).orElseThrow(() -> new IllegalArgumentException("Item not found: %d".formatted(dto.id())));

        item.setCode(dto.code());
        item.setName(dto.name());
        item.setType(dto.type());
        item.setTier(dto.tier());
        item.setDescription(dto.description());
        item.setMaterials(resolveMaterials(dto.materialIds()));
        item.setResourceTypes(resolveResourceTypes(dto.resourceTypeIds()));
        item.setResearch(resolveResearch(dto.researchId()));
        item.markModifiedSinceParent();

        var updated = itemRepository.save(item);
        return EntityMapper.toDTO(itemRepository.findByIdWithRelations(updated.getId()).orElse(updated));
    }

    private Set<Material> resolveMaterials(Set<Long> ids) {
        return resolveAll(ids, "Material", materialRepository::findAllById, Material::getId);
    }

    private Set<ResourceType> resolveResourceTypes(Set<Long> ids) {
        return resolveAll(ids, "ResourceType", resourceTypeRepository::findAllById, ResourceType::getId);
    }

    /** Resolves referenced ids in one query; unknown ids are rejected instead of silently dropped. */
    private static <T> Set<T> resolveAll(Set<Long> ids, String entityName, Function<Iterable<Long>, List<T>> finder, Function<T, Long> idExtractor) {
        if (ids == null || ids.isEmpty()) return new HashSet<>();
        var found = finder.apply(ids);
        if (found.size() != ids.size()) {
            var foundIds = found.stream().map(idExtractor).collect(Collectors.toSet());
            var missingIds = ids.stream().filter(id -> !foundIds.contains(id)).toList();
            throw new IllegalArgumentException("%s not found: %s".formatted(entityName, missingIds));
        }
        return new HashSet<>(found);
    }

    private Research resolveResearch(Long researchId) {
        if (researchId == null) return null;
        return researchRepository.findById(researchId).orElseThrow(() -> new IllegalArgumentException("Research not found: %d".formatted(researchId)));
    }

    @Transactional
    public void delete(Long id) {
        versionContext.assertActiveVersionEditable();
        log.info("Deleting item: {}", id);
        itemRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Optional<ItemDTO> findById(Long id) {
        return itemRepository.findByIdWithRelations(id).map(EntityMapper::toDTO);
    }

    @Transactional(readOnly = true)
    public List<ItemDTO> findAll() {
        return EntityMapper.toItemDTOList(itemRepository.findAllWithRelations(versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public List<ItemDTO> findByTier(Integer tier) {
        return EntityMapper.toItemDTOList(itemRepository.findByVersionIdAndTierOrderByName(versionContext.getActiveVersionId(), tier));
    }

    @Transactional(readOnly = true)
    public List<ItemDTO> findByType(String type) {
        return EntityMapper.toItemDTOList(itemRepository.findByVersionIdAndTypeOrderByTierAscNameAsc(versionContext.getActiveVersionId(), type));
    }

    @Transactional(readOnly = true)
    public List<ItemDTO> findByResearch(Long researchId) {
        return EntityMapper.toItemDTOList(itemRepository.findByVersionIdAndResearchIdOrderByName(versionContext.getActiveVersionId(), researchId));
    }

    @Transactional(readOnly = true)
    public List<ItemDTO> search(String searchTerm) {
        return EntityMapper.toItemDTOList(itemRepository.findByVersionIdAndNameContainingIgnoreCase(versionContext.getActiveVersionId(), searchTerm));
    }

    @Transactional(readOnly = true)
    public List<String> getAllTypes() {
        return itemRepository.findAllTypes(versionContext.getActiveVersionId());
    }

    @Transactional(readOnly = true)
    public List<ItemDTO> findItemsWithoutResearch() {
        return EntityMapper.toItemDTOList(itemRepository.findItemsWithoutResearch(versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code) {
        return itemRepository.existsByCodeAndVersionId(code, versionContext.getActiveVersionId());
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code, Long excludeId) {
        return itemRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId())
                .map(item -> !item.getId().equals(excludeId))
                .orElse(false);
    }

    private void validateItem(ItemDTO dto) {
        if (dto.code() == null || dto.code().isBlank()) {
            throw new IllegalArgumentException("Item code cannot be empty");
        }
        if (dto.name() == null || dto.name().isBlank()) {
            throw new IllegalArgumentException("Item name cannot be empty");
        }
        if (dto.type() == null || dto.type().isBlank()) {
            throw new IllegalArgumentException("Item type cannot be empty");
        }
        if (dto.tier() == null || dto.tier() < DomainRules.MIN_TIER || dto.tier() > DomainRules.MAX_TIER) {
            throw new IllegalArgumentException("Item tier must be between %d and %d".formatted(DomainRules.MIN_TIER, DomainRules.MAX_TIER));
        }
    }

    private void validateCodeUnique(String code, Long currentId) {
        itemRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId()).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new IllegalArgumentException("Item code '%s' already exists".formatted(code));
            }
        });
    }

}
