package com.gamedata.domain.mapper;

import com.gamedata.domain.dto.*;
import com.gamedata.domain.entity.*;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class EntityMapper {
    private EntityMapper() {
    }

    // --- Skill ---

    public static SkillDTO toDTO(Skill skill) {
        if (skill == null) return null;
        return SkillDTO.builder()
                .id(skill.getId())
                .name(skill.getName())
                .description(skill.getDescription())
                .color(Objects.requireNonNullElse(skill.getColor(), "#3498db"))
                .build();
    }

    public static List<SkillDTO> toSkillDTOList(List<Skill> skills) {
        return mapList(skills, EntityMapper::toDTO);
    }

    // --- ResourceType ---

    public static ResourceTypeDTO toDTO(ResourceType resourceType) {
        if (resourceType == null) return null;
        return ResourceTypeDTO.builder()
                .id(resourceType.getId())
                .name(resourceType.getName())
                .description(resourceType.getDescription())
                .durability(resourceType.getDurability())
                .weight(resourceType.getWeight())
                .inflammability(resourceType.getInflammability())
                .decayRate(resourceType.getDecayRate())
                .materialCount(safeLazySize(resourceType::getMaterials))
                .build();
    }

    public static List<ResourceTypeDTO> toResourceTypeDTOList(List<ResourceType> resourceTypes) {
        return mapList(resourceTypes, EntityMapper::toDTO);
    }

    // --- Material ---

    public static MaterialDTO toDTO(Material material) {
        if (material == null) return null;
        var rt = material.getResourceType();
        return MaterialDTO.builder()
                .id(material.getId())
                .name(material.getName())
                .tier(material.getTier())
                .resourceTypeId(rt != null ? rt.getId() : null)
                .resourceTypeName(rt != null ? rt.getName() : "")
                .build();
    }

    public static List<MaterialDTO> toMaterialDTOList(List<Material> materials) {
        return mapList(materials, EntityMapper::toDTO);
    }

    // --- Item ---

    public static ItemDTO toDTO(Item item) {
        if (item == null) return null;

        var materialIds = safeLazyIds(item::getMaterials, Material::getId);
        var materialNames = safeLazyNames(item::getMaterials, Material::getName);
        var rtIds = safeLazyIds(item::getResourceTypes, ResourceType::getId);
        var rtNames = safeLazyNames(item::getResourceTypes, ResourceType::getName);
        var research = item.getResearch();

        return ItemDTO.builder()
                .id(item.getId())
                .name(item.getName())
                .type(item.getType())
                .tier(item.getTier())
                .description(item.getDescription())
                .materialIds(materialIds)
                .materialNames(materialNames)
                .resourceTypeIds(rtIds)
                .resourceTypeNames(rtNames)
                .researchId(research != null ? research.getId() : null)
                .researchName(research != null ? research.getName() : "")
                .build();
    }

    public static List<ItemDTO> toItemDTOList(List<Item> items) {
        return mapList(items, EntityMapper::toDTO);
    }

    // --- Research ---

    public static ResearchDTO toDTO(Research research) {
        if (research == null) return null;

        var unlockedNames = safeLazyNames(research::getUnlockedItems, Item::getName);
        var unlockedCount = safeLazySize(research::getUnlockedItems);
        var prereqIds = safeLazyIds(research::getPrerequisites, Research::getId);
        var prereqNames = safeLazyNames(research::getPrerequisites, Research::getName);
        var skill = research.getSkill();

        return ResearchDTO.builder()
                .id(research.getId())
                .name(research.getName())
                .tier(research.getTier())
                .description(research.getDescription())
                .skillId(skill != null ? skill.getId() : null)
                .skillName(skill != null ? skill.getName() : "")
                .prerequisiteIds(prereqIds)
                .prerequisiteNames(prereqNames)
                .unlockedItemCount(unlockedCount)
                .unlockedItemNames(unlockedNames)
                .gameplayWeight(research.getGameplayWeight())
                .build();
    }

    public static List<ResearchDTO> toResearchDTOList(List<Research> researches) {
        return mapList(researches, EntityMapper::toDTO);
    }

    // --- Utility helpers ---

    private static <T, R> List<R> mapList(List<T> source, Function<T, R> mapper) {
        return source.stream().map(mapper).toList();
    }

    private static <T> int safeLazySize(java.util.function.Supplier<? extends Collection<T>> supplier) {
        try {
            var collection = supplier.get();
            return collection != null ? collection.size() : 0;
        } catch (Exception _) {
            return 0;
        }
    }

    private static <T> Set<Long> safeLazyIds(
            java.util.function.Supplier<? extends Collection<T>> supplier,
            Function<T, Long> idExtractor) {
        try {
            var collection = supplier.get();
            if (collection == null) return Set.of();
            return collection.stream().map(idExtractor).collect(Collectors.toSet());
        } catch (Exception _) {
            return Set.of();
        }
    }

    private static <T> List<String> safeLazyNames(
            java.util.function.Supplier<? extends Collection<T>> supplier,
            Function<T, String> nameExtractor) {
        try {
            var collection = supplier.get();
            if (collection == null) return List.of();
            return collection.stream().map(nameExtractor).toList();
        } catch (Exception _) {
            return List.of();
        }
    }
}
