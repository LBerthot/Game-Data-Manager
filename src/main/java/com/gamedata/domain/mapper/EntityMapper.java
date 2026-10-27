package com.gamedata.domain.mapper;

import com.gamedata.domain.GameplayWeights;
import com.gamedata.domain.dto.*;
import com.gamedata.domain.entity.*;

import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Entity → DTO conversion.
 * Mapping must run inside an open persistence context (service methods are
 * {@code @Transactional(readOnly = true)}): lazy relations are loaded on demand
 * rather than silently reported as empty. Missing fetch joins surface as real
 * exceptions instead of wrong zeroes.
 */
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
                .abilityCount(collectionSize(skill::getAbilities))
                .actionCount(collectionSize(skill::getActions))
                .build();
    }

    private static List<SkillCharacteristicLinkDTO> mapCharacteristicLinks(Skill skill) {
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
                .materialCount(collectionSize(resourceType::getMaterials))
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

        var materialIds = associationIds(item::getMaterials, Material::getId);
        var materialNames = associationNames(item::getMaterials, Material::getName);
        var rtIds = associationIds(item::getResourceTypes, ResourceType::getId);
        var rtNames = associationNames(item::getResourceTypes, ResourceType::getName);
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

        var unlockedNames = associationNames(research::getUnlockedItems, Item::getName);
        var unlockedCount = collectionSize(research::getUnlockedItems);
        var prereqIds = associationIds(research::getPrerequisites, Research::getId);
        var prereqNames = associationNames(research::getPrerequisites, Research::getName);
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
                .gameplayWeight(GameplayWeights.of(unlockedCount, collectionSize(research::getUnlockedBy)))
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
        return toDTO(characteristic, 0, 0);
    }

    /**
     * Action/ability counts are query-derived and must be supplied by the service
     * (grouped count queries); the linked-skill count comes from the fetched relation.
     */
    public static CharacteristicDTO toDTO(Characteristic characteristic, int linkedActionCount, int linkedAbilityCount) {
        if (characteristic == null) return null;
        return CharacteristicDTO.builder()
                .id(characteristic.getId())
                .code(characteristic.getCode())
                .name(characteristic.getName())
                .description(characteristic.getDescription())
                .color(Objects.requireNonNullElse(characteristic.getColor(), "#e74c3c"))
                .linkedSkillCount(collectionSize(characteristic::getLinkedSkills))
                .linkedActionCount(linkedActionCount)
                .linkedAbilityCount(linkedAbilityCount)
                .build();
    }

    // --- Utility helpers ---

    private static <T, R> List<R> mapList(List<T> source, Function<T, R> mapper) {
        return source.stream().map(mapper).toList();
    }

    private static <T> int collectionSize(Supplier<? extends Collection<T>> supplier) {
        var collection = supplier.get();
        return collection != null ? collection.size() : 0;
    }

    private static <T> Set<Long> associationIds(Supplier<? extends Collection<T>> supplier, Function<T, Long> idExtractor) {
        var collection = supplier.get();
        if (collection == null) return Set.of();
        return collection.stream().map(idExtractor).collect(Collectors.toSet());
    }

    private static <T> List<String> associationNames(Supplier<? extends Collection<T>> supplier, Function<T, String> nameExtractor) {
        var collection = supplier.get();
        if (collection == null) return List.of();
        return collection.stream().map(nameExtractor).toList();
    }
}
