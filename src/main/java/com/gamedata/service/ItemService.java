package com.gamedata.service;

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
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ItemService {
    private final ItemRepository itemRepository;
    private final MaterialRepository materialRepository;
    private final ResourceTypeRepository resourceTypeRepository;
    private final ResearchRepository researchRepository;

    @Transactional
    public ItemDTO create(ItemDTO dto) {
        log.info("Creating item: {}", dto.name());
        validateItem(dto);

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

        var saved = itemRepository.save(item);
        return EntityMapper.toDTO(itemRepository.findByIdWithRelations(saved.getId()).orElse(saved));
    }

    @Transactional
    public ItemDTO update(ItemDTO dto) {
        log.info("Updating item: {}", dto.id());
        validateItem(dto);

        var item = itemRepository.findByIdWithRelations(dto.id()).orElseThrow(() -> new IllegalArgumentException("Item not found: ".concat(dto.id().toString())));

        item.setCode(dto.code());
        item.setName(dto.name());
        item.setType(dto.type());
        item.setTier(dto.tier());
        item.setDescription(dto.description());
        item.setMaterials(resolveMaterials(dto.materialIds()));
        item.setResourceTypes(resolveResourceTypes(dto.resourceTypeIds()));
        item.setResearch(resolveResearch(dto.researchId()));

        var updated = itemRepository.save(item);
        return EntityMapper.toDTO(itemRepository.findByIdWithRelations(updated.getId()).orElse(updated));
    }

    private Set<Material> resolveMaterials(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) return new HashSet<>();
        return ids.stream()
                .map(materialRepository::findById)
                .flatMap(Optional::stream)
                .collect(Collectors.toCollection(HashSet::new));
    }

    private Set<ResourceType> resolveResourceTypes(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) return new HashSet<>();
        return ids.stream()
                .map(resourceTypeRepository::findById)
                .flatMap(Optional::stream)
                .collect(Collectors.toCollection(HashSet::new));
    }

    private Research resolveResearch(Long researchId) {
        if (researchId == null) return null;
        return researchRepository.findById(researchId)
                .orElseThrow(() -> new IllegalArgumentException("Research not found: ".concat(researchId.toString())));
    }

    @Transactional
    public void delete(Long id) {
        log.info("Deleting item: {}", id);
        itemRepository.deleteById(id);
    }

    public Optional<ItemDTO> findById(Long id) {
        return itemRepository.findByIdWithRelations(id).map(EntityMapper::toDTO);
    }

    public List<ItemDTO> findAll() {
        return EntityMapper.toItemDTOList(itemRepository.findAllWithRelations());
    }

    public List<ItemDTO> findByTier(Integer tier) {
        return EntityMapper.toItemDTOList(itemRepository.findByTierOrderByName(tier));
    }

    public List<ItemDTO> findByType(String type) {
        return EntityMapper.toItemDTOList(itemRepository.findByTypeOrderByTierAscNameAsc(type));
    }

    public List<ItemDTO> findByResearch(Long researchId) {
        return EntityMapper.toItemDTOList(itemRepository.findByResearchIdOrderByName(researchId));
    }

    public List<ItemDTO> search(String searchTerm) {
        return EntityMapper.toItemDTOList(itemRepository.findByNameContainingIgnoreCase(searchTerm));
    }

    public List<String> getAllTypes() {
        return itemRepository.findAllTypes();
    }

    public List<ItemDTO> findItemsWithoutResearch() {
        return EntityMapper.toItemDTOList(itemRepository.findItemsWithoutResearch());
    }

    public boolean existsByCode(String code) {
        return itemRepository.existsByCode(code);
    }

    public boolean existsByCode(String code, Long excludeId) {
        return itemRepository.findByCode(code)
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
        if (dto.tier() == null || dto.tier() < 1 || dto.tier() > 6) {
            throw new IllegalArgumentException("Item tier must be between 1 and 6");
        }
    }
}
