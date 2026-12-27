package com.gamedata.service;

import com.gamedata.domain.entity.*;
import com.gamedata.persistence.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/**
 * Full-copy engine: duplicates every business row of a source version into a
 * fresh target version, remapping all internal references to the new ids.
 * Copied rows carry {@code originId}/{@code originVersionId} pointing at their
 * immediate source and are reset to {@code modifiedSinceParent=false}.
 *
 * Copy order follows FK dependencies: skills, characteristics and resource
 * types first (no outgoing references), then dependent rows, and research
 * prerequisites are wired in a second pass once every research copy exists.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VersionCopyService {

    private final SkillRepository skillRepository;
    private final CharacteristicRepository characteristicRepository;
    private final ResourceTypeRepository resourceTypeRepository;
    private final ResearchRepository researchRepository;
    private final MaterialRepository materialRepository;
    private final ItemRepository itemRepository;
    private final SkillActionRepository skillActionRepository;
    private final AbilityRepository abilityRepository;
    private final SkillCharacteristicLinkRepository linkRepository;
    private final ActionCharacteristicDistributionRepository distributionRepository;

    /** Row counts per copied table — used for logging and assertions in tests. */
    public record CopyStats(int skills, int characteristics, int resourceTypes, int researches, int materials, int items, int skillActions, int abilities, int links, int distributions) {
        public int total() {
            return skills + characteristics + resourceTypes + researches + materials + items + skillActions + abilities + links + distributions;
        }
    }

    @Transactional
    public CopyStats copyRows(DataVersion source, DataVersion target) {
        var skillMap = copySkills(source, target);
        var characteristicMap = copyCharacteristics(source, target);
        var resourceTypeMap = copyResourceTypes(source, target);
        var researchMap = copyResearches(source, target, skillMap);
        var materialMap = copyMaterials(source, target, resourceTypeMap);
        int items = copyItems(source, target, materialMap, resourceTypeMap, researchMap);
        var actionMap = copySkillActions(source, target, skillMap);
        int abilities = copyAbilities(source, target, skillMap, characteristicMap);
        int links = copyLinks(source, target, skillMap, characteristicMap);
        int distributions = copyDistributions(source, target, actionMap, characteristicMap);

        var stats = new CopyStats(skillMap.size(), characteristicMap.size(), resourceTypeMap.size(),
                researchMap.size(), materialMap.size(), items, actionMap.size(), abilities, links, distributions);
        log.info("Copied {} rows from version {} to version {}", stats.total(), source.getId(), target.getId());
        return stats;
    }

    private void stampCopy(VersionedEntity copy, VersionedEntity source, DataVersion target) {
        copy.setVersion(target);
        copy.setOriginId(source.getId());
        copy.setOriginVersionId(source.getVersion().getId());
        copy.setModifiedSinceParent(false);
    }

    private Map<Long, Skill> copySkills(DataVersion source, DataVersion target) {
        var map = new HashMap<Long, Skill>();
        for (var src : skillRepository.findAllByVersionIdOrderByNameAsc(source.getId())) {
            var copy = Skill.builder()
                    .code(src.getCode()).name(src.getName()).description(src.getDescription())
                    .color(src.getColor()).category(src.getCategory())
                    .build();
            stampCopy(copy, src, target);
            map.put(src.getId(), skillRepository.save(copy));
        }
        return map;
    }

    private Map<Long, Characteristic> copyCharacteristics(DataVersion source, DataVersion target) {
        var map = new HashMap<Long, Characteristic>();
        for (var src : characteristicRepository.findAllWithLinkedSkills(source.getId())) {
            var copy = Characteristic.builder()
                    .code(src.getCode()).name(src.getName()).description(src.getDescription())
                    .color(src.getColor())
                    .build();
            stampCopy(copy, src, target);
            map.put(src.getId(), characteristicRepository.save(copy));
        }
        return map;
    }

    private Map<Long, ResourceType> copyResourceTypes(DataVersion source, DataVersion target) {
        var map = new HashMap<Long, ResourceType>();
        for (var src : resourceTypeRepository.findAllWithMaterials(source.getId())) {
            var copy = ResourceType.builder()
                    .code(src.getCode()).name(src.getName()).description(src.getDescription())
                    .durability(src.getDurability()).weight(src.getWeight())
                    .inflammability(src.getInflammability()).decayRate(src.getDecayRate())
                    .build();
            stampCopy(copy, src, target);
            map.put(src.getId(), resourceTypeRepository.save(copy));
        }
        return map;
    }

    private Map<Long, Research> copyResearches(DataVersion source, DataVersion target, Map<Long, Skill> skillMap) {
        var sources = researchRepository.findAllWithSkillAndPrerequisites(source.getId());
        var map = new HashMap<Long, Research>();
        for (var src : sources) {
            var copy = Research.builder()
                    .code(src.getCode()).name(src.getName()).tier(src.getTier()).description(src.getDescription())
                    .skill(src.getSkill() == null ? null : skillMap.get(src.getSkill().getId()))
                    .build();
            stampCopy(copy, src, target);
            map.put(src.getId(), researchRepository.save(copy));
        }
        // Second pass: prerequisites reference other researches, all copies must exist first.
        for (var src : sources) {
            var copy = map.get(src.getId());
            for (var prerequisite : src.getPrerequisites()) {
                var prerequisiteCopy = map.get(prerequisite.getId());
                if (prerequisiteCopy == null) {
                    log.warn("Research {} has prerequisite {} outside version {} — skipped", src.getId(), prerequisite.getId(), source.getId());
                    continue;
                }
                copy.getPrerequisites().add(prerequisiteCopy);
            }
        }
        return map;
    }

    private Map<Long, Material> copyMaterials(DataVersion source, DataVersion target, Map<Long, ResourceType> resourceTypeMap) {
        var map = new HashMap<Long, Material>();
        for (var src : materialRepository.findAllWithResourceType(source.getId())) {
            var copy = Material.builder()
                    .code(src.getCode()).name(src.getName()).tier(src.getTier())
                    .resourceType(src.getResourceType() == null ? null : resourceTypeMap.get(src.getResourceType().getId()))
                    .build();
            stampCopy(copy, src, target);
            map.put(src.getId(), materialRepository.save(copy));
        }
        return map;
    }

    private int copyItems(DataVersion source, DataVersion target, Map<Long, Material> materialMap, Map<Long, ResourceType> resourceTypeMap, Map<Long, Research> researchMap) {
        int count = 0;
        for (var src : itemRepository.findAllWithRelations(source.getId())) {
            var copy = Item.builder()
                    .code(src.getCode()).name(src.getName()).type(src.getType()).tier(src.getTier())
                    .description(src.getDescription())
                    .research(src.getResearch() == null ? null : researchMap.get(src.getResearch().getId()))
                    .build();
            stampCopy(copy, src, target);
            for (var material : src.getMaterials()) {
                var materialCopy = materialMap.get(material.getId());
                if (materialCopy != null) copy.getMaterials().add(materialCopy);
            }
            for (var resourceType : src.getResourceTypes()) {
                var resourceTypeCopy = resourceTypeMap.get(resourceType.getId());
                if (resourceTypeCopy != null) copy.getResourceTypes().add(resourceTypeCopy);
            }
            itemRepository.save(copy);
            count++;
        }
        return count;
    }

    private Map<Long, SkillAction> copySkillActions(DataVersion source, DataVersion target, Map<Long, Skill> skillMap) {
        var map = new HashMap<Long, SkillAction>();
        for (var src : skillActionRepository.findAllWithDistributions(source.getId())) {
            var copy = SkillAction.builder()
                    .code(src.getCode()).name(src.getName()).description(src.getDescription())
                    .skill(src.getSkill() == null ? null : skillMap.get(src.getSkill().getId()))
                    .baseXp(src.getBaseXp()).tierModifier(src.getTierModifier()).usageFrequency(src.getUsageFrequency())
                    .build();
            stampCopy(copy, src, target);
            map.put(src.getId(), skillActionRepository.save(copy));
        }
        return map;
    }

    private int copyAbilities(DataVersion source, DataVersion target, Map<Long, Skill> skillMap, Map<Long, Characteristic> characteristicMap) {
        int count = 0;
        for (var src : abilityRepository.findAllWithSkill(source.getId())) {
            var copy = Ability.builder()
                    .code(src.getCode()).name(src.getName()).description(src.getDescription())
                    .skill(src.getSkill() == null ? null : skillMap.get(src.getSkill().getId()))
                    .characteristic(src.getCharacteristic() == null ? null : characteristicMap.get(src.getCharacteristic().getId()))
                    .unlockLevel(src.getUnlockLevel()).effectDescription(src.getEffectDescription())
                    .build();
            stampCopy(copy, src, target);
            abilityRepository.save(copy);
            count++;
        }
        return count;
    }

    private int copyLinks(DataVersion source, DataVersion target, Map<Long, Skill> skillMap, Map<Long, Characteristic> characteristicMap) {
        int count = 0;
        for (var src : linkRepository.findAllByVersionIdWithRelations(source.getId())) {
            var copy = SkillCharacteristicLink.builder()
                    .skill(skillMap.get(src.getSkill().getId()))
                    .characteristic(characteristicMap.get(src.getCharacteristic().getId()))
                    .weight(src.getWeight())
                    .build();
            stampCopy(copy, src, target);
            linkRepository.save(copy);
            count++;
        }
        return count;
    }

    private int copyDistributions(DataVersion source, DataVersion target, Map<Long, SkillAction> actionMap, Map<Long, Characteristic> characteristicMap) {
        int count = 0;
        for (var src : distributionRepository.findAllByVersionIdWithRelations(source.getId())) {
            var copy = ActionCharacteristicDistribution.builder()
                    .skillAction(actionMap.get(src.getSkillAction().getId()))
                    .characteristic(characteristicMap.get(src.getCharacteristic().getId()))
                    .percentage(src.getPercentage())
                    .build();
            stampCopy(copy, src, target);
            distributionRepository.save(copy);
            count++;
        }
        return count;
    }
}
