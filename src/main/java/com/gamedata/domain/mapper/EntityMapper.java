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
                .code(skill.getCode())
                .name(skill.getName())
                .description(skill.getDescription())
                .color(Objects.requireNonNullElse(skill.getColor(), "#3498db"))
                .category(skill.getCategory() != null ? skill.getCategory().name() : null)
                .characteristicLinks(mapCharacteristicLinks(skill))
                .abilityCount(safeLazySize(skill::getAbilities))
                .actionCount(safeLazySize(skill::getActions))
                .build();
    }

    private static List<SkillCharacteristicLinkDTO> mapCharacteristicLinks(Skill skill) {
        try {
            var links = skill.getCharacteristicLinks();
            if (links == null) return List.of();
            return links.stream().map(link -> {
                var charac = link.getCharacteristic();
                return SkillCharacteristicLinkDTO.builder()
                        .id(link.getId())
                        .characteristicId(charac != null ? charac.getId() : null)
                        .characteristicCode(charac != null ? charac.getCode() : "")
                        .characteristicName(charac != null ? charac.getName() : "")
                        .weight(link.getWeight())
                        .build();
            }).toList();
        } catch (Exception _) {
            return List.of();
        }
    }

    public static List<SkillDTO> toSkillDTOList(List<Skill> skills) {
        return mapList(skills, EntityMapper::toDTO);
    }

    // --- ResourceType ---

    public static ResourceTypeDTO toDTO(ResourceType resourceType) {
        if (resourceType == null) return null;
        return ResourceTypeDTO.builder()
                .id(resourceType.getId())
                .code(resourceType.getCode())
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
                .code(material.getCode())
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
                .code(item.getCode())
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
                .code(research.getCode())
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

    // --- SkillAction ---

    public static SkillActionDTO toDTO(SkillAction action) {
        if (action == null) return null;
        var skill = action.getSkill();
        return SkillActionDTO.builder()
                .id(action.getId())
                .code(action.getCode())
                .skillId(skill != null ? skill.getId() : null)
                .skillName(skill != null ? skill.getName() : "")
                .name(action.getName())
                .description(action.getDescription())
                .baseXp(action.getBaseXp())
                .tierModifier(action.getTierModifier())
                .usageFrequency(action.getUsageFrequency())
                .distributions(mapDistributions(action))
                .build();
    }

    private static List<ActionCharacteristicDistributionDTO> mapDistributions(SkillAction action) {
        try {
            var dists = action.getDistributions();
            if (dists == null) return List.of();
            return dists.stream().map(d -> {
                var charac = d.getCharacteristic();
                return ActionCharacteristicDistributionDTO.builder()
                        .id(d.getId())
                        .characteristicId(charac != null ? charac.getId() : null)
                        .characteristicCode(charac != null ? charac.getCode() : "")
                        .percentage(d.getPercentage())
                        .build();
            }).toList();
        } catch (Exception _) {
            return List.of();
        }
    }

    public static List<SkillActionDTO> toSkillActionDTOList(List<SkillAction> actions) {
        return mapList(actions, EntityMapper::toDTO);
    }

    // --- Ability ---

    public static AbilityDTO toDTO(Ability ability) {
        if (ability == null) return null;
        var skill = ability.getSkill();
        var charac = ability.getCharacteristic();
        return AbilityDTO.builder()
                .id(ability.getId())
                .code(ability.getCode())
                .skillId(skill != null ? skill.getId() : null)
                .skillName(skill != null ? skill.getName() : "")
                .characteristicId(charac != null ? charac.getId() : null)
                .characteristicName(charac != null ? charac.getName() : "")
                .name(ability.getName())
                .description(ability.getDescription())
                .unlockLevel(ability.getUnlockLevel())
                .effectDescription(ability.getEffectDescription())
                .build();
    }

    public static List<AbilityDTO> toAbilityDTOList(List<Ability> abilities) {
        return mapList(abilities, EntityMapper::toDTO);
    }

    // --- Characteristic ---

    public static CharacteristicDTO toDTO(Characteristic characteristic) {
        if (characteristic == null) return null;
        return CharacteristicDTO.builder()
                .id(characteristic.getId())
                .code(characteristic.getCode())
                .name(characteristic.getName())
                .description(characteristic.getDescription())
                .color(Objects.requireNonNullElse(characteristic.getColor(), "#e74c3c"))
                .linkedSkillCount(safeLazySize(characteristic::getLinkedSkills))
                .linkedActionCount(0)
                .linkedAbilityCount(0)
                .build();
    }

    public static List<CharacteristicDTO> toCharacteristicDTOList(List<Characteristic> characteristics) {
        return mapList(characteristics, EntityMapper::toDTO);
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
