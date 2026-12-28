package com.gamedata.service;

import com.gamedata.domain.entity.*;
import com.gamedata.persistence.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Full-copy engine: duplicates every business row of one or several source
 * versions into a fresh target version, remapping all internal references to
 * the new ids. Copied rows carry {@code originId}/{@code originVersionId}
 * pointing at their immediate source and are reset to
 * {@code modifiedSinceParent=false}.
 *
 * Copy order follows FK dependencies: skills, characteristics and resource
 * types first (no outgoing references), then dependent rows, and research
 * prerequisites are wired in a second pass once every research copy exists.
 *
 * Multi-source copies (package creation with several dependencies) process the
 * sources in priority order, first-one-wins: when two sources hold rows sharing
 * the same business key (code, or resolved parent pair for links/distributions),
 * the row from the earlier source is kept and the duplicate is not copied — but
 * the id mapping still points the duplicate at the winning copy, so references
 * resolve to the canonical row. Divergent duplicates are reported as conflicts.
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

    /** A divergent duplicate dropped during a multi-source copy, first-one-wins. */
    public record CopyConflict(String entityType, String code, String keptVersionLabel, String droppedVersionLabel) {}

    public record CopyResult(CopyStats stats, List<CopyConflict> conflicts) {}

    private record IdPair(Long first, Long second) {}

    /** Mutable state shared across the sources of one multi-source copy. */
    private static class CopyState {
        final DataVersion target;
        final Map<Long, Skill> skillMap = new HashMap<>();
        final Map<Long, Characteristic> characteristicMap = new HashMap<>();
        final Map<Long, ResourceType> resourceTypeMap = new HashMap<>();
        final Map<Long, Research> researchMap = new HashMap<>();
        final Map<Long, Material> materialMap = new HashMap<>();
        final Map<Long, SkillAction> actionMap = new HashMap<>();
        /** Business key ("type:code") of coded rows already copied → the source row they were copied from. */
        final Map<String, VersionedEntity> seenCodedRows = new HashMap<>();
        /** Business key of the first source row copied per code → the version it came from, for conflict reporting. */
        final Map<String, DataVersion> seenVersions = new HashMap<>();
        /** Resolved (skillCopyId, characteristicCopyId) pairs already copied. */
        final Set<IdPair> seenLinkPairs = new HashSet<>();
        /** Resolved (actionCopyId, characteristicCopyId) pairs already copied. */
        final Set<IdPair> seenDistributionPairs = new HashSet<>();
        final List<CopyConflict> conflicts = new ArrayList<>();
        final Set<String> reportedConflictKeys = new HashSet<>();
        int skills, characteristics, resourceTypes, researches, materials, items, skillActions, abilities, links, distributions;

        CopyState(DataVersion target) {
            this.target = target;
        }

        CopyResult result() {
            var stats = new CopyStats(skills, characteristics, resourceTypes, researches, materials,
                    items, skillActions, abilities, links, distributions);
            return new CopyResult(stats, List.copyOf(conflicts));
        }
    }

    @Transactional
    public CopyStats copyRows(DataVersion source, DataVersion target) {
        return copyRowsMulti(target, List.of(source)).stats();
    }

    /**
     * Copies every source in priority order into the target — the first source
     * holding a given business key wins, later duplicates are remapped onto the
     * winning copy instead of being duplicated.
     */
    @Transactional
    public CopyResult copyRowsMulti(DataVersion target, List<DataVersion> orderedSources) {
        var state = new CopyState(target);
        for (var source : orderedSources) {
            copySource(source, state);
        }
        var result = state.result();
        log.info("Copied {} rows into version {} from {} source(s), {} conflict(s)",
                result.stats().total(), target.getId(), orderedSources.size(), result.conflicts().size());
        return result;
    }

    /**
     * Read-only replication of the multi-source deduplication over coded rows —
     * the conflicts a copy of these sources would produce, so the UI can ask for
     * confirmation before creating anything. Links and distributions follow their
     * parent rows and never diverge on their own, so they are not scanned.
     */
    @Transactional(readOnly = true)
    public List<CopyConflict> analyzeConflicts(List<DataVersion> orderedSources) {
        var seenRows = new HashMap<String, VersionedEntity>();
        var seenSources = new HashMap<String, DataVersion>();
        var conflicts = new ArrayList<CopyConflict>();
        var reportedKeys = new HashSet<String>();
        for (var source : orderedSources) {
            scanCodedRows(source, (row, entityType) -> {
                var key = entityType.concat(":").concat(extractCode(row));
                var keptSource = seenRows.get(key);
                if (keptSource == null) {
                    seenRows.put(key, row);
                    seenSources.put(key, source);
                } else if (isDivergent(keptSource, row) && sameTier(seenSources.get(key), source) && reportedKeys.add(key)) {
                    conflicts.add(new CopyConflict(entityType, extractCode(row), versionLabel(seenSources.get(key)), versionLabel(source)));
                }
            });
        }
        return conflicts;
    }

    /** Iterates every coded row of a version, table by table — order is irrelevant since codes are unique within a version. */
    private void scanCodedRows(DataVersion source, java.util.function.BiConsumer<VersionedEntity, String> consumer) {
        skillRepository.findAllByVersionIdOrderByNameAsc(source.getId()).forEach(row -> consumer.accept(row, "skill"));
        characteristicRepository.findAllWithLinkedSkills(source.getId()).forEach(row -> consumer.accept(row, "characteristic"));
        resourceTypeRepository.findAllWithMaterials(source.getId()).forEach(row -> consumer.accept(row, "resourceType"));
        researchRepository.findAllWithSkillAndPrerequisites(source.getId()).forEach(row -> consumer.accept(row, "research"));
        materialRepository.findAllWithResourceType(source.getId()).forEach(row -> consumer.accept(row, "material"));
        itemRepository.findAllWithRelations(source.getId()).forEach(row -> consumer.accept(row, "item"));
        skillActionRepository.findAllWithDistributions(source.getId()).forEach(row -> consumer.accept(row, "skillAction"));
        abilityRepository.findAllWithSkill(source.getId()).forEach(row -> consumer.accept(row, "ability"));
    }

    private void copySource(DataVersion source, CopyState state) {
        copySkills(source, state);
        copyCharacteristics(source, state);
        copyResourceTypes(source, state);
        copyResearches(source, state);
        copyMaterials(source, state);
        copyItems(source, state);
        copySkillActions(source, state);
        copyAbilities(source, state);
        copyLinks(source, state);
        copyDistributions(source, state);
    }

    private void stampCopy(VersionedEntity copy, VersionedEntity source, DataVersion target) {
        copy.setVersion(target);
        copy.setOriginId(source.getId());
        copy.setOriginVersionId(source.getVersion().getId());
        copy.setModifiedSinceParent(false);
    }

    private static String versionLabel(DataVersion version) {
        return version.getDataPackage().getCode().concat(" ").concat(version.getVersionCode());
    }

    /**
     * Overriding lower-tier content is the normal purpose of a package — a mod is
     * expected to reshape core or DLC rows — so only same-tier disagreements are
     * worth a confirmation: mod versus mod, DLC versus DLC.
     */
    private static boolean sameTier(DataVersion keptVersion, DataVersion droppedVersion) {
        return keptVersion.getDataPackage().getType() == droppedVersion.getDataPackage().getType();
    }

    /**
     * A duplicate is worth confirming when its two versions may diverge: at least
     * one was modified since its parent, or both are originals sharing a code
     * without any lineage link.
     */
    private static boolean isDivergent(VersionedEntity keptSource, VersionedEntity droppedSource) {
        if (keptSource.isModifiedSinceParent() || droppedSource.isModifiedSinceParent()) {
            return true;
        }
        return keptSource.getOriginId() == null && droppedSource.getOriginId() == null;
    }

    /**
     * Registers the copy of a coded row, or — when the code is already taken by an
     * earlier source — remaps the duplicate onto the winning copy. Returns the copy
     * when the row was effectively copied, {@code null} when it was deduplicated.
     */
    private <T extends VersionedEntity> T dedupe(String entityType, T sourceRow, T copy, DataVersion source, CopyState state) {
        var key = entityType.concat(":").concat(extractCode(sourceRow));
        var keptSource = state.seenCodedRows.get(key);
        if (keptSource == null) {
            state.seenCodedRows.put(key, sourceRow);
            state.seenVersions.put(key, source);
            return copy;
        }
        var keptVersion = state.seenVersions.get(key);
        if (isDivergent(keptSource, sourceRow) && sameTier(keptVersion, source) && state.reportedConflictKeys.add(key)) {
            state.conflicts.add(new CopyConflict(entityType, extractCode(sourceRow), versionLabel(keptVersion), versionLabel(source)));
        }
        return null;
    }

    private static String extractCode(VersionedEntity row) {
        if (row instanceof Skill skill) return skill.getCode();
        if (row instanceof Characteristic characteristic) return characteristic.getCode();
        if (row instanceof ResourceType resourceType) return resourceType.getCode();
        if (row instanceof Research research) return research.getCode();
        if (row instanceof Material material) return material.getCode();
        if (row instanceof Item item) return item.getCode();
        if (row instanceof SkillAction action) return action.getCode();
        if (row instanceof Ability ability) return ability.getCode();
        throw new IllegalArgumentException("Not a coded entity: ".concat(row.getClass().getSimpleName()));
    }

    private void copySkills(DataVersion source, CopyState state) {
        for (var src : skillRepository.findAllByVersionIdOrderByNameAsc(source.getId())) {
            var copy = Skill.builder()
                    .code(src.getCode()).name(src.getName()).description(src.getDescription())
                    .color(src.getColor()).category(src.getCategory())
                    .build();
            var kept = dedupe("skill", src, copy, source, state);
            if (kept == null) {
                remap(state.skillMap, src.getId(), seenWinnerId(state, "skill", src.getCode()));
                continue;
            }
            stampCopy(copy, src, state.target);
            state.skillMap.put(src.getId(), skillRepository.save(copy));
            state.skills++;
        }
    }

    /** Id of the source row whose copy won the deduplication for this key. */
    private Long seenWinnerId(CopyState state, String entityType, String code) {
        var winner = state.seenCodedRows.get(entityType.concat(":").concat(code));
        return winner == null ? null : winner.getId();
    }

    private void copyCharacteristics(DataVersion source, CopyState state) {
        for (var src : characteristicRepository.findAllWithLinkedSkills(source.getId())) {
            var copy = Characteristic.builder()
                    .code(src.getCode()).name(src.getName()).description(src.getDescription())
                    .color(src.getColor())
                    .build();
            var kept = dedupe("characteristic", src, copy, source, state);
            if (kept == null) {
                remap(state.characteristicMap, src.getId(), seenWinnerId(state, "characteristic", src.getCode()));
                continue;
            }
            stampCopy(copy, src, state.target);
            state.characteristicMap.put(src.getId(), characteristicRepository.save(copy));
            state.characteristics++;
        }
    }

    /** Points the duplicate source id at the copy of the winning source row. */
    private static <T extends VersionedEntity> void remap(Map<Long, T> map, Long duplicateSourceId, Long winnerSourceId) {
        var winnerCopy = map.get(winnerSourceId);
        if (winnerCopy != null) {
            map.put(duplicateSourceId, winnerCopy);
        }
    }

    private void copyResourceTypes(DataVersion source, CopyState state) {
        for (var src : resourceTypeRepository.findAllWithMaterials(source.getId())) {
            var copy = ResourceType.builder()
                    .code(src.getCode()).name(src.getName()).description(src.getDescription())
                    .durability(src.getDurability()).weight(src.getWeight())
                    .inflammability(src.getInflammability()).decayRate(src.getDecayRate())
                    .build();
            var kept = dedupe("resourceType", src, copy, source, state);
            if (kept == null) {
                remap(state.resourceTypeMap, src.getId(), seenWinnerId(state, "resourceType", src.getCode()));
                continue;
            }
            stampCopy(copy, src, state.target);
            state.resourceTypeMap.put(src.getId(), resourceTypeRepository.save(copy));
            state.resourceTypes++;
        }
    }

    private void copyResearches(DataVersion source, CopyState state) {
        var sources = researchRepository.findAllWithSkillAndPrerequisites(source.getId());
        var copiedSources = new ArrayList<Research>();
        for (var src : sources) {
            var copy = Research.builder()
                    .code(src.getCode()).name(src.getName()).tier(src.getTier()).description(src.getDescription())
                    .skill(src.getSkill() == null ? null : state.skillMap.get(src.getSkill().getId()))
                    .build();
            var kept = dedupe("research", src, copy, source, state);
            if (kept == null) {
                remap(state.researchMap, src.getId(), seenWinnerId(state, "research", src.getCode()));
                continue;
            }
            stampCopy(copy, src, state.target);
            state.researchMap.put(src.getId(), researchRepository.save(copy));
            copiedSources.add(src);
            state.researches++;
        }
        // Second pass: prerequisites reference other researches, all copies must exist first.
        for (var src : copiedSources) {
            var copy = state.researchMap.get(src.getId());
            for (var prerequisite : src.getPrerequisites()) {
                var prerequisiteCopy = state.researchMap.get(prerequisite.getId());
                if (prerequisiteCopy == null) {
                    log.warn("Research {} has prerequisite {} outside version {} — skipped", src.getId(), prerequisite.getId(), source.getId());
                    continue;
                }
                copy.getPrerequisites().add(prerequisiteCopy);
            }
        }
    }

    private void copyMaterials(DataVersion source, CopyState state) {
        for (var src : materialRepository.findAllWithResourceType(source.getId())) {
            var copy = Material.builder()
                    .code(src.getCode()).name(src.getName()).tier(src.getTier())
                    .resourceType(src.getResourceType() == null ? null : state.resourceTypeMap.get(src.getResourceType().getId()))
                    .build();
            var kept = dedupe("material", src, copy, source, state);
            if (kept == null) {
                remap(state.materialMap, src.getId(), seenWinnerId(state, "material", src.getCode()));
                continue;
            }
            stampCopy(copy, src, state.target);
            state.materialMap.put(src.getId(), materialRepository.save(copy));
            state.materials++;
        }
    }

    private void copyItems(DataVersion source, CopyState state) {
        for (var src : itemRepository.findAllWithRelations(source.getId())) {
            var copy = Item.builder()
                    .code(src.getCode()).name(src.getName()).type(src.getType()).tier(src.getTier())
                    .description(src.getDescription())
                    .research(src.getResearch() == null ? null : state.researchMap.get(src.getResearch().getId()))
                    .build();
            var kept = dedupe("item", src, copy, source, state);
            if (kept == null) {
                continue;
            }
            stampCopy(copy, src, state.target);
            for (var material : src.getMaterials()) {
                var materialCopy = state.materialMap.get(material.getId());
                if (materialCopy != null) copy.getMaterials().add(materialCopy);
            }
            for (var resourceType : src.getResourceTypes()) {
                var resourceTypeCopy = state.resourceTypeMap.get(resourceType.getId());
                if (resourceTypeCopy != null) copy.getResourceTypes().add(resourceTypeCopy);
            }
            itemRepository.save(copy);
            state.items++;
        }
    }

    private void copySkillActions(DataVersion source, CopyState state) {
        for (var src : skillActionRepository.findAllWithDistributions(source.getId())) {
            var copy = SkillAction.builder()
                    .code(src.getCode()).name(src.getName()).description(src.getDescription())
                    .skill(src.getSkill() == null ? null : state.skillMap.get(src.getSkill().getId()))
                    .baseXp(src.getBaseXp()).tierModifier(src.getTierModifier()).usageFrequency(src.getUsageFrequency())
                    .build();
            var kept = dedupe("skillAction", src, copy, source, state);
            if (kept == null) {
                remap(state.actionMap, src.getId(), seenWinnerId(state, "skillAction", src.getCode()));
                continue;
            }
            stampCopy(copy, src, state.target);
            if (copy.getSkill() != null) copy.getSkill().getActions().add(copy);
            state.actionMap.put(src.getId(), skillActionRepository.save(copy));
            state.skillActions++;
        }
    }

    private void copyAbilities(DataVersion source, CopyState state) {
        for (var src : abilityRepository.findAllWithSkill(source.getId())) {
            var copy = Ability.builder()
                    .code(src.getCode()).name(src.getName()).description(src.getDescription())
                    .skill(src.getSkill() == null ? null : state.skillMap.get(src.getSkill().getId()))
                    .characteristic(src.getCharacteristic() == null ? null : state.characteristicMap.get(src.getCharacteristic().getId()))
                    .unlockLevel(src.getUnlockLevel()).effectDescription(src.getEffectDescription())
                    .build();
            var kept = dedupe("ability", src, copy, source, state);
            if (kept == null) {
                continue;
            }
            stampCopy(copy, src, state.target);
            if (copy.getSkill() != null) copy.getSkill().getAbilities().add(copy);
            abilityRepository.save(copy);
            state.abilities++;
        }
    }

    private void copyLinks(DataVersion source, CopyState state) {
        for (var src : linkRepository.findAllByVersionIdWithRelations(source.getId())) {
            var skillCopy = state.skillMap.get(src.getSkill().getId());
            var characteristicCopy = state.characteristicMap.get(src.getCharacteristic().getId());
            if (skillCopy == null || characteristicCopy == null) {
                log.warn("Link {} references rows outside version {} — skipped", src.getId(), source.getId());
                continue;
            }
            if (!state.seenLinkPairs.add(new IdPair(skillCopy.getId(), characteristicCopy.getId()))) {
                continue;
            }
            var copy = SkillCharacteristicLink.builder()
                    .skill(skillCopy)
                    .characteristic(characteristicCopy)
                    .weight(src.getWeight())
                    .build();
            stampCopy(copy, src, state.target);
            skillCopy.getCharacteristicLinks().add(copy);
            characteristicCopy.getLinkedSkills().add(copy);
            linkRepository.save(copy);
            state.links++;
        }
    }

    private void copyDistributions(DataVersion source, CopyState state) {
        for (var src : distributionRepository.findAllByVersionIdWithRelations(source.getId())) {
            var actionCopy = state.actionMap.get(src.getSkillAction().getId());
            var characteristicCopy = state.characteristicMap.get(src.getCharacteristic().getId());
            if (actionCopy == null || characteristicCopy == null) {
                log.warn("Distribution {} references rows outside version {} — skipped", src.getId(), source.getId());
                continue;
            }
            if (!state.seenDistributionPairs.add(new IdPair(actionCopy.getId(), characteristicCopy.getId()))) {
                continue;
            }
            var copy = ActionCharacteristicDistribution.builder()
                    .skillAction(actionCopy)
                    .characteristic(characteristicCopy)
                    .percentage(src.getPercentage())
                    .build();
            stampCopy(copy, src, state.target);
            actionCopy.getDistributions().add(copy);
            distributionRepository.save(copy);
            state.distributions++;
        }
    }
}
