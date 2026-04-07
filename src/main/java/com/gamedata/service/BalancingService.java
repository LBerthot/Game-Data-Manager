package com.gamedata.service;

import com.gamedata.domain.dto.*;
import com.gamedata.domain.entity.SkillCategory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BalancingService {

    public static final String RESEARCH = "Research";
    public static final String SKILL = "Skill";
    public static final String CHARACTERISTIC = "Characteristic";
    public static final String ACTION = "Action";
    private static final String NBR_CODE = "NBR";
    private final ResearchService researchService;
    private final ItemService itemService;
    private final SkillService skillService;
    private final CharacteristicService characteristicService;
    private final AbilityService abilityService;
    private final SkillActionService skillActionService;

    public double calculateGameplayWeight(ResearchDTO research, List<ResearchDTO> allResearches) {
        long childCount = allResearches.stream()
                .filter(r -> r.prerequisiteIds().contains(research.id()))
                .count();
        // Formula: items * 3 + child researches * 5 (no tier influence)
        return research.unlockedItemCount() * 3.0 + childCount * 5.0;
    }
    
    public double calculateGameplayWeight(ResearchDTO research) {
        // Fallback without child count - uses stored value or items only
        return research.unlockedItemCount() * 3.0;
    }

    public Map<Integer, Long> getResearchCountByTier() {
        return researchService.findAll().stream()
                .collect(Collectors.groupingBy(ResearchDTO::tier, Collectors.counting()));
    }

    public Map<Integer, Long> getItemCountByTier() {
        return itemService.findAll().stream()
                .collect(Collectors.groupingBy(ItemDTO::tier, Collectors.counting()));
    }

    public Map<String, Long> getItemCountByType() {
        return itemService.findAll().stream()
                .collect(Collectors.groupingBy(ItemDTO::type, Collectors.counting()));
    }

    public Map<String, Long> getWeightDistribution() {
        var allResearches = researchService.findAll();
        return allResearches.stream()
                .collect(Collectors.groupingBy(r -> classifyWeight(calculateGameplayWeight(r, allResearches)), Collectors.counting()));
    }

    private static String classifyWeight(double weight) {
        if (weight == 0) return "0";
        if (weight <= 10) return "1-10";
        if (weight <= 25) return "11-25";
        if (weight <= 50) return "26-50";
        return "50+";
    }

    public List<ResearchDTO> findIsolatedResearches() {
        return researchService.findIsolatedResearches();
    }

    public List<ItemDTO> findOrphanItems() {
        return itemService.findItemsWithoutResearch();
    }

    public List<ResearchDTO> findOverpoweredResearches(double weightThreshold) {
        var allResearches = researchService.findAll();
        return allResearches.stream()
                .filter(r -> calculateGameplayWeight(r, allResearches) > weightThreshold)
                .sorted(Comparator.comparingDouble((ResearchDTO r) -> calculateGameplayWeight(r, allResearches)).reversed())
                .toList();
    }

    public List<BalanceIssue> analyzeBalance() {
        var issues = new ArrayList<BalanceIssue>();
        var allResearches = researchService.findAll();
        var researchMap = allResearches.stream()
                .collect(Collectors.toMap(ResearchDTO::id, r -> r));

        checkIsolatedResearches(issues);
        checkOrphanItems(issues);
        checkTierGaps(issues);
        checkPrerequisiteTierViolations(issues, allResearches, researchMap);
        checkItemTierGaps(issues, researchMap);
        checkHighWeightResearches(issues, allResearches);
        var allSkills = skillService.findAll();
        var allActions = skillActionService.findAll();
        var allCharacteristics = characteristicService.findAll();

        checkSkillsWithoutCharacteristics(issues, allSkills);
        checkSkillsWithoutCategory(issues, allSkills);
        checkSkillCharacteristicsWeightInvalid(issues, allSkills);
        checkSkillTooManyCharacteristics(issues, allSkills);
        checkSkillsWithoutAbilities(issues, allSkills);
        checkSkillIncompleteAbilities(issues, allSkills);
        var allAbilities = abilityService.findAll();
        checkSkillAbilityLevelGap(issues, allAbilities);
        checkSkillsWithoutActions(issues, allSkills, allActions);
        checkUnusedCharacteristics(issues, allSkills, allCharacteristics);
        checkCharacteristicOverused(issues, allSkills, allCharacteristics);
        checkCharacteristicUnderused(issues, allSkills, allCharacteristics);
        checkCharacteristicAbilityImbalance(issues, allAbilities, allCharacteristics);
        checkCharacteristicNoAbilities(issues, allAbilities, allCharacteristics);
        checkCharacteristicActionImbalance(issues, allActions, allCharacteristics);
        checkCharacteristicNoActions(issues, allActions, allCharacteristics);
        checkActionDistributionTotals(issues, allActions);
        checkActionNoXp(issues, allActions);
        checkActionDistributionUnlinkedChar(issues, allActions, allSkills);
        checkSkillXpImbalance(issues, allActions);
        checkActionUsageXpBalance(issues, allActions);
        checkActionXpTooHighForFrequency(issues, allActions);
        checkSkillTooFewActions(issues, allSkills, allActions);
        checkSkillXpProgression(issues, allSkills, allActions);
        checkCharacteristicTooFewActions(issues, allActions, allCharacteristics);
        checkCharacteristicXpProgression(issues, allActions, allCharacteristics);
        checkCategoryEmpty(issues, allSkills);
        checkCategoryImbalanced(issues, allSkills);
        checkResearchNoSkill(issues, allResearches);
        checkItemNoMaterials(issues);

        return issues;
    }

    private void checkIsolatedResearches(List<BalanceIssue> issues) {
        findIsolatedResearches().forEach(research ->
                issues.add(new BalanceIssue(
                        BalanceIssueType.ISOLATED_RESEARCH,
                        "Research '%s' has no prerequisites and unlocks no items".formatted(research.name()),
                        research.id(), RESEARCH)));
    }

    private void checkOrphanItems(List<BalanceIssue> issues) {
        findOrphanItems().forEach(item ->
                issues.add(new BalanceIssue(
                        BalanceIssueType.ORPHAN_ITEM,
                        "Item '%s' is not linked to any research".formatted(item.name()),
                        item.id(), "Item")));
    }

    private void checkTierGaps(List<BalanceIssue> issues) {
        var researchByTier = getResearchCountByTier();
        for (int tier = 1; tier <= 6; tier++) {
            if (researchByTier.getOrDefault(tier, 0L) == 0) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.TIER_GAP,
                        "No researches found for tier %d".formatted(tier),
                        null, RESEARCH));
            }
        }
    }

    private void checkPrerequisiteTierViolations(List<BalanceIssue> issues, List<ResearchDTO> allResearches, Map<Long, ResearchDTO> researchMap) {
        for (var research : allResearches) {
            for (var prereqId : research.prerequisiteIds()) {
                var prereq = researchMap.get(prereqId);
                if (prereq != null && prereq.tier() > research.tier()) {
                    issues.add(new BalanceIssue(
                            BalanceIssueType.TIER_PREREQUISITE_VIOLATION,
                            "Research '%s' (T%d) has higher tier prerequisite '%s' (T%d)".formatted(research.name(), research.tier(), prereq.name(), prereq.tier()),
                            research.id(), RESEARCH));
                }
            }
        }
    }

    private void checkItemTierGaps(List<BalanceIssue> issues, Map<Long, ResearchDTO> researchMap) {
        for (var item : itemService.findAll()) {
            var researchId = item.researchId();
            if (researchId != null) {
                var research = researchMap.get(researchId);
                if (research != null) {
                    var tierDiff = Math.abs(item.tier() - research.tier());
                    if (tierDiff > 1) {
                        issues.add(new BalanceIssue(
                                BalanceIssueType.ITEM_TIER_GAP,
                                "Item '%s' (T%d) has tier gap of %d with research '%s' (T%d)".formatted(item.name(), item.tier(), tierDiff, research.name(), research.tier()),
                                item.id(), "Item"));
                    }
                }
            }
        }
    }

    private void checkHighWeightResearches(List<BalanceIssue> issues, List<ResearchDTO> allResearches) {
        for (var research : allResearches) {
            var weight = calculateGameplayWeight(research, allResearches);
            if (weight > 50.0) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.HIGH_WEIGHT,
                        "Research '%s' has high gameplay weight: %.1f".formatted(research.name(), weight),
                        research.id(), RESEARCH));
            }
        }
    }

    private void checkSkillsWithoutCharacteristics(List<BalanceIssue> issues, List<SkillDTO> allSkills) {
        allSkills.stream()
                .filter(s -> s.characteristicLinks() == null || s.characteristicLinks().isEmpty())
                .forEach(skill -> issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_NO_CHARACTERISTICS,
                        "Skill '%s' has no linked characteristics".formatted(skill.name()),
                        skill.id(), SKILL)));
    }

    private void checkSkillsWithoutCategory(List<BalanceIssue> issues, List<SkillDTO> allSkills) {
        allSkills.stream()
                .filter(s -> s.category() == null)
                .forEach(skill -> issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_NO_CATEGORY,
                        "Skill '%s' has no category assigned".formatted(skill.name()),
                        skill.id(), SKILL)));
    }

    private void checkSkillCharacteristicsWeightInvalid(List<BalanceIssue> issues, List<SkillDTO> allSkills) {
        for (var skill : allSkills) {
            if (skill.characteristicLinks() == null || skill.characteristicLinks().isEmpty()) continue;
            var totalWeight = skill.characteristicLinks().stream()
                    .mapToDouble(l -> l.weight() != null ? l.weight() : 0.0)
                    .sum();
            if (Math.abs(totalWeight - 100.0) > 0.01) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_CHARACTERISTICS_WEIGHT_INVALID,
                        "Skill '%s' characteristic weights total %.1f%% (should be 100%%)".formatted(skill.name(), totalWeight),
                        skill.id(), SKILL));
            }
        }
    }

    private void checkSkillTooManyCharacteristics(List<BalanceIssue> issues, List<SkillDTO> allSkills) {
        allSkills.stream()
                .filter(s -> s.characteristicLinks() != null && s.characteristicLinks().size() > 5)
                .forEach(skill -> issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_TOO_MANY_CHARACTERISTICS,
                        "Skill '%s' has %d linked characteristics (max recommended: 4)".formatted(skill.name(), skill.characteristicLinks().size()),
                        skill.id(), SKILL)));
    }

    private void checkSkillsWithoutAbilities(List<BalanceIssue> issues, List<SkillDTO> allSkills) {
        allSkills.stream()
                .filter(s -> s.abilityCount() == 0)
                .forEach(skill -> issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_NO_ABILITIES,
                        "Skill '%s' has no abilities defined".formatted(skill.name()),
                        skill.id(), SKILL)));
    }

    private void checkSkillIncompleteAbilities(List<BalanceIssue> issues, List<SkillDTO> allSkills) {
        allSkills.stream()
                .filter(s -> s.abilityCount() > 0 && s.abilityCount() < 10)
                .forEach(skill -> issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_INCOMPLETE_ABILITIES,
                        "Skill '%s' has %d/10 abilities defined".formatted(skill.name(), skill.abilityCount()),
                        skill.id(), SKILL)));
    }

    private void checkSkillAbilityLevelGap(List<BalanceIssue> issues, List<AbilityDTO> allAbilities) {
        var abilitiesBySkill = allAbilities.stream()
                .filter(a -> a.skillId() != null)
                .collect(Collectors.groupingBy(AbilityDTO::skillId));

        for (var entry : abilitiesBySkill.entrySet()) {
            var sorted = entry.getValue().stream()
                    .sorted(Comparator.comparingInt(AbilityDTO::unlockLevel))
                    .toList();
            for (int i = 1; i < sorted.size(); i++) {
                var gap = sorted.get(i).unlockLevel() - sorted.get(i - 1).unlockLevel();
                if (gap > 20) {
                    issues.add(new BalanceIssue(
                            BalanceIssueType.SKILL_ABILITY_LEVEL_GAP,
                            "Skill '%s' has ability level gap of %d between levels %d and %d".formatted(
                                    sorted.get(i).skillName(), gap, sorted.get(i - 1).unlockLevel(), sorted.get(i).unlockLevel()),
                            entry.getKey(), SKILL));
                }
            }
        }
    }

    private void checkSkillsWithoutActions(List<BalanceIssue> issues, List<SkillDTO> allSkills, List<SkillActionDTO> allActions) {
        var skillIdsWithActions = allActions.stream()
                .map(SkillActionDTO::skillId)
                .collect(Collectors.toSet());

        allSkills.stream()
                .filter(s -> !skillIdsWithActions.contains(s.id()))
                .forEach(skill -> issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_NO_ACTIONS,
                        "Skill '%s' has no actions defined".formatted(skill.name()),
                        skill.id(), SKILL)));
    }

    private Set<Long> getUsedCharacteristicIds(List<SkillDTO> allSkills) {
        return allSkills.stream()
                .filter(s -> s.characteristicLinks() != null)
                .flatMap(s -> s.characteristicLinks().stream())
                .map(SkillCharacteristicLinkDTO::characteristicId)
                .collect(Collectors.toSet());
    }

    private void checkUnusedCharacteristics(List<BalanceIssue> issues, List<SkillDTO> allSkills, List<CharacteristicDTO> allCharacteristics) {
        var usedCharacteristicIds = getUsedCharacteristicIds(allSkills);

        allCharacteristics.stream()
                .filter(c -> !NBR_CODE.equals(c.code()))
                .filter(c -> !usedCharacteristicIds.contains(c.id()))
                .forEach(c -> issues.add(new BalanceIssue(
                        BalanceIssueType.UNUSED_CHARACTERISTIC,
                        "Characteristic '%s' (%s) is not linked to any skill".formatted(c.name(), c.code()),
                        c.id(), CHARACTERISTIC)));
    }

    private void checkCharacteristicOverused(List<BalanceIssue> issues, List<SkillDTO> allSkills, List<CharacteristicDTO> allCharacteristics) {
        if (allSkills.isEmpty()) return;
        var charUsageCount = new HashMap<Long, Long>();
        allSkills.stream()
                .filter(s -> s.characteristicLinks() != null)
                .flatMap(s -> s.characteristicLinks().stream())
                .forEach(l -> charUsageCount.merge(l.characteristicId(), 1L, Long::sum));

        var threshold = (long) Math.ceil(allSkills.size() * 0.8);
        for (var c : allCharacteristics) {
            if (NBR_CODE.equals(c.code())) continue;
            var count = charUsageCount.getOrDefault(c.id(), 0L);
            if (count >= threshold) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_OVERUSED,
                        "Characteristic '%s' (%s) is linked to %d/%d skills (>80%%)".formatted(c.name(), c.code(), count, allSkills.size()),
                        c.id(), CHARACTERISTIC));
            }
        }
    }

    private void checkCharacteristicUnderused(List<BalanceIssue> issues, List<SkillDTO> allSkills, List<CharacteristicDTO> allCharacteristics) {
        var charUsageCount = new HashMap<Long, Long>();
        allSkills.stream()
                .filter(s -> s.characteristicLinks() != null)
                .flatMap(s -> s.characteristicLinks().stream())
                .forEach(l -> charUsageCount.merge(l.characteristicId(), 1L, Long::sum));

        for (var c : allCharacteristics) {
            if (NBR_CODE.equals(c.code())) continue;
            var count = charUsageCount.getOrDefault(c.id(), 0L);
            if (count == 1) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_UNDERUSED,
                        "Characteristic '%s' (%s) is linked to only %d skill(s) (recommended: >= 2)".formatted(c.name(), c.code(), count),
                        c.id(), CHARACTERISTIC));
            }
        }
    }

    private void checkCharacteristicNoAbilities(List<BalanceIssue> issues, List<AbilityDTO> allAbilities, List<CharacteristicDTO> allCharacteristics) {
        var charIdsWithAbilities = allAbilities.stream()
                .map(AbilityDTO::characteristicId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        allCharacteristics.stream()
                .filter(c -> !charIdsWithAbilities.contains(c.id()))
                .forEach(c -> issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_NO_ABILITIES,
                        "Characteristic '%s' (%s) has no abilities defined".formatted(c.name(), c.code()),
                        c.id(), CHARACTERISTIC)));
    }

    private void checkCharacteristicAbilityImbalance(List<BalanceIssue> issues, List<AbilityDTO> allAbilities, List<CharacteristicDTO> allCharacteristics) {
        var countByChar = allAbilities.stream()
                .filter(a -> a.characteristicId() != null)
                .collect(Collectors.groupingBy(AbilityDTO::characteristicId, Collectors.counting()));

        if (countByChar.size() < 2) return;
        var avg = countByChar.values().stream().mapToLong(Long::longValue).average().orElse(0);
        if (avg == 0) return;

        var charMap = allCharacteristics.stream().collect(Collectors.toMap(CharacteristicDTO::id, c -> c));
        for (var entry : countByChar.entrySet()) {
            var c = charMap.get(entry.getKey());
            if (c == null) continue;
            var ratio = entry.getValue() / avg;
            if (ratio > 2.0) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_ABILITY_OVERLOADED,
                        "Characteristic '%s' (%s) has %d abilities (avg: %.1f) — significantly more than others".formatted(c.name(), c.code(), entry.getValue(), avg),
                        c.id(), CHARACTERISTIC));
            } else if (ratio < 0.5) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_ABILITY_UNDERLOADED,
                        "Characteristic '%s' (%s) has %d abilities (avg: %.1f) — significantly fewer than others".formatted(c.name(), c.code(), entry.getValue(), avg),
                        c.id(), CHARACTERISTIC));
            }
        }
    }

    private void checkCharacteristicNoActions(List<BalanceIssue> issues, List<SkillActionDTO> allActions, List<CharacteristicDTO> allCharacteristics) {
        var charIdsWithActions = allActions.stream()
                .filter(a -> a.distributions() != null)
                .flatMap(a -> a.distributions().stream())
                .map(ActionCharacteristicDistributionDTO::characteristicId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        allCharacteristics.stream()
                .filter(c -> !NBR_CODE.equals(c.code()))
                .filter(c -> !charIdsWithActions.contains(c.id()))
                .forEach(c -> issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_NO_ACTIONS,
                        "Characteristic '%s' (%s) has no actions distributing XP to it".formatted(c.name(), c.code()),
                        c.id(), CHARACTERISTIC)));
    }

    private void checkCharacteristicActionImbalance(List<BalanceIssue> issues, List<SkillActionDTO> allActions, List<CharacteristicDTO> allCharacteristics) {
        var countByChar = allActions.stream()
                .filter(a -> a.distributions() != null)
                .flatMap(a -> a.distributions().stream())
                .filter(d -> d.characteristicId() != null)
                .collect(Collectors.groupingBy(ActionCharacteristicDistributionDTO::characteristicId, Collectors.counting()));

        // Exclude NBR from imbalance check
        allCharacteristics.stream()
                .filter(c -> NBR_CODE.equals(c.code()))
                .map(CharacteristicDTO::id)
                .findFirst().ifPresent(countByChar::remove);

        if (countByChar.size() < 2) return;
        var avg = countByChar.values().stream().mapToLong(Long::longValue).average().orElse(0);
        if (avg == 0) return;

        var charMap = allCharacteristics.stream().collect(Collectors.toMap(CharacteristicDTO::id, c -> c));
        for (var entry : countByChar.entrySet()) {
            var c = charMap.get(entry.getKey());
            if (c == null) continue;
            var ratio = entry.getValue() / avg;
            if (ratio > 2.0) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_ACTION_OVERLOADED,
                        "Characteristic '%s' (%s) receives XP from %d action distributions (avg: %.1f) — significantly more than others".formatted(c.name(), c.code(), entry.getValue(), avg),
                        c.id(), CHARACTERISTIC));
            } else if (ratio < 0.5) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_ACTION_UNDERLOADED,
                        "Characteristic '%s' (%s) receives XP from %d action distributions (avg: %.1f) — significantly fewer than others".formatted(c.name(), c.code(), entry.getValue(), avg),
                        c.id(), CHARACTERISTIC));
            }
        }
    }

    private void checkActionDistributionTotals(List<BalanceIssue> issues, List<SkillActionDTO> allActions) {
        for (var action : allActions) {
            if (action.distributions() == null || action.distributions().isEmpty()) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.ACTION_NO_DISTRIBUTION,
                        "Action '%s' (skill: %s) has no XP distribution".formatted(action.name(), action.skillName()),
                        action.id(), ACTION));
                continue;
            }
            var total = action.distributions().stream()
                    .mapToDouble(d -> d.percentage() != null ? d.percentage() : 0.0)
                    .sum();
            if (Math.abs(total - 100.0) > 0.01) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.ACTION_DISTRIBUTION_INVALID,
                        "Action '%s' (skill: %s) XP distribution totals %.1f%% (should be 100%%)".formatted(action.name(), action.skillName(), total),
                        action.id(), ACTION));
            }
        }
    }

    private void checkActionNoXp(List<BalanceIssue> issues, List<SkillActionDTO> allActions) {
        allActions.stream()
                .filter(a -> a.baseXp() == null || a.baseXp() == 0.0)
                .forEach(action -> issues.add(new BalanceIssue(
                        BalanceIssueType.ACTION_NO_XP,
                        "Action '%s' (skill: %s) has no base XP".formatted(action.name(), action.skillName()),
                        action.id(), ACTION)));
    }

    private void checkActionDistributionUnlinkedChar(List<BalanceIssue> issues, List<SkillActionDTO> allActions, List<SkillDTO> allSkills) {
        var skillCharMap = allSkills.stream()
                .filter(s -> s.characteristicLinks() != null)
                .collect(Collectors.toMap(SkillDTO::id, s -> s.characteristicLinks().stream()
                        .map(SkillCharacteristicLinkDTO::characteristicId)
                        .collect(Collectors.toSet())));

        for (var action : allActions) {
            if (action.distributions() == null || action.skillId() == null) continue;
            var linkedCharIds = skillCharMap.getOrDefault(action.skillId(), Set.of());
            for (var dist : action.distributions()) {
                if (dist.characteristicId() != null && !linkedCharIds.contains(dist.characteristicId())) {
                    issues.add(new BalanceIssue(
                            BalanceIssueType.ACTION_DISTRIBUTION_UNLINKED_CHAR,
                            "Action '%s' distributes XP to characteristic '%s' not linked to its skill".formatted(action.name(), dist.characteristicCode()),
                            action.id(), ACTION));
                }
            }
        }
    }

    private void checkSkillXpImbalance(List<BalanceIssue> issues, List<SkillActionDTO> allActions) {
        var actionsBySkill = allActions.stream()
                .filter(a -> a.baseXp() != null && a.baseXp() > 0 && a.skillId() != null
                        && a.usageFrequency() != null && a.usageFrequency() > 0)
                .collect(Collectors.groupingBy(SkillActionDTO::skillId));

        for (var entry : actionsBySkill.entrySet()) {
            // Compare effective XP rates (XP * actions/hour for that frequency)
            var actions = entry.getValue();
            var skillName = actions.getFirst().skillName();
            var effectiveRates = actions.stream()
                    .mapToDouble(a -> avgXpAcrossTiers(a.baseXp(), a.tierModifier()) * frequencyToActionsPerHour(a.usageFrequency()))
                    .sorted().toArray();
            if (effectiveRates.length >= 2) {
                var ratio = effectiveRates[effectiveRates.length - 1] / effectiveRates[0];
                if (ratio > 10.0) {
                    issues.add(new BalanceIssue(
                            BalanceIssueType.SKILL_XP_IMBALANCE,
                            "Skill '%s' has effective XP rate imbalance: min=%.0f, max=%.0f (ratio: %.1fx)"
                                    .formatted(skillName, effectiveRates[0], effectiveRates[effectiveRates.length - 1], ratio),
                            entry.getKey(), SKILL));
                }
            }
        }
    }

    private void checkActionUsageXpBalance(List<BalanceIssue> issues, List<SkillActionDTO> allActions) {
        var validActions = allActions.stream()
                .filter(a -> a.baseXp() != null && a.baseXp() > 0
                        && a.usageFrequency() != null && a.usageFrequency() > 0)
                .toList();

        if (validActions.size() < 2) return;

        // Effective XP/hour = avgXpAcrossTiers * actionsPerHour(freq)
        // High frequency actions are performed more often, so they contribute more XP/hour
        var effectiveRates = validActions.stream()
                .mapToDouble(a -> avgXpAcrossTiers(a.baseXp(), a.tierModifier()) * frequencyToActionsPerHour(a.usageFrequency()))
                .sorted().toArray();

        var avgRate = Arrays.stream(effectiveRates).average().orElse(0);
        if (avgRate == 0) return;

        for (var action : validActions) {
            var actionsPerHour = frequencyToActionsPerHour(action.usageFrequency());
            var rate = avgXpAcrossTiers(action.baseXp(), action.tierModifier()) * actionsPerHour;
            var deviationRatio = rate / avgRate;
            if (deviationRatio > 3.5) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.ACTION_XP_RATE_TOO_HIGH,
                        "Action '%s' effective XP/h (%.0f = avg tier XP %.0f × %.0f actions/h [freq %d]) is %.1fx the average (%.0f) — too rewarding"
                                .formatted(action.name(), rate, avgXpAcrossTiers(action.baseXp(), action.tierModifier()), actionsPerHour, action.usageFrequency(), deviationRatio, avgRate),
                        action.id(), ACTION));
            } else if (deviationRatio < 0.25) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.ACTION_XP_RATE_TOO_LOW,
                        "Action '%s' effective XP/h (%.0f = avg tier XP %.0f × %.0f actions/h [freq %d]) is %.1fx the average (%.0f) — under-rewarding"
                                .formatted(action.name(), rate, avgXpAcrossTiers(action.baseXp(), action.tierModifier()), actionsPerHour, action.usageFrequency(), deviationRatio, avgRate),
                        action.id(), ACTION));
            }
        }
    }

    private void checkActionXpTooHighForFrequency(List<BalanceIssue> issues, List<SkillActionDTO> allActions) {
        // Warn when a high-frequency action gives too much XP per execution.
        // High-freq actions are performed very often, so even small XP adds up fast.
        // Suggested max base XP per frequency level (skill portion = 70%):
        //   freq 5 (720/h): baseXp should be low  — max ~10 XP → ~5040 skill XP/h
        //   freq 4 (360/h): baseXp moderate       — max ~20 XP → ~5040 skill XP/h
        //   freq 3 (180/h): baseXp moderate-high  — max ~40 XP → ~5040 skill XP/h
        //   freq 1-2: no restriction (rare actions can afford high XP)
        for (var action : allActions) {
            if (action.baseXp() == null || action.baseXp() <= 0
                    || action.usageFrequency() == null || action.usageFrequency() < 3) continue;
            var avgTierXp = avgXpAcrossTiers(action.baseXp(), action.tierModifier());
            var actionsPerHour = frequencyToActionsPerHour(action.usageFrequency());
            var skillXpPerHour = avgTierXp * 0.70 * actionsPerHour;
            // If a single action alone maxes a skill in under the minimum target, it's too much
            if (skillXpPerHour > SKILL_LVL100_XP / SKILL_MIN_HOURS) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.ACTION_XP_TOO_HIGH_FOR_FREQUENCY,
                        "Action '%s' (freq %d, ~%.0f/h) gives %.0f skill XP/h alone — would max a skill in ~%.0fh. Reduce base XP or frequency."
                                .formatted(action.name(), action.usageFrequency(), actionsPerHour, skillXpPerHour, SKILL_LVL100_XP / skillXpPerHour),
                        action.id(), ACTION));
            }
        }
    }

    private void checkSkillTooFewActions(List<BalanceIssue> issues, List<SkillDTO> allSkills, List<SkillActionDTO> allActions) {
        var actionsBySkill = allActions.stream()
                .filter(a -> a.skillId() != null)
                .collect(Collectors.groupingBy(SkillActionDTO::skillId, Collectors.counting()));

        for (var skill : allSkills) {
            var count = actionsBySkill.getOrDefault(skill.id(), 0L);
            if (count > 0 && count < 3) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_TOO_FEW_ACTIONS,
                        "Skill '%s' has only %d action(s) — at least 3 recommended for balanced progression"
                                .formatted(skill.name(), count),
                        skill.id(), SKILL));
            }
        }
    }

    private static final double SKILL_LVL100_XP = 290_000.0;
    private static final double CHAR_LVL100_XP = 900_000.0;
    private static final int NUM_TIERS = 6;
    private static final double SKILL_MIN_HOURS = 40.0;
    private static final double SKILL_MAX_HOURS = 80.0;
    private static final double CHAR_MIN_HOURS = 120.0;
    private static final double CHAR_MAX_HOURS = 160.0;

    /**
     * Maps usage frequency (1-5) to estimated actions per hour.
     * Frequency is suggestive of how often a player performs this action:
     *   1 = Very Rare   (~30 actions/hour, e.g., repairing a damaged block)
     *   2 = Rare         (~72 actions/hour)
     *   3 = Moderate     (~180 actions/hour)
     *   4 = Frequent     (~360 actions/hour)
     *   5 = Very Frequent (~720 actions/hour, e.g., placing building blocks, ~1 per 5s)
     * A high-frequency action with high XP will cause very fast leveling.
     * A low-frequency action can afford higher XP per execution without breaking balance.
     */
    static double frequencyToActionsPerHour(int frequency) {
        return switch (frequency) {
            case 1 -> 30.0;
            case 2 -> 72.0;
            case 3 -> 180.0;
            case 4 -> 360.0;
            case 5 -> 720.0;
            default -> frequency > 5 ? 720.0 : 30.0;
        };
    }

    /**
     * Computes the average XP across all tiers for an action.
     * Tier 1 = baseXp, Tier 2 = baseXp * tierMod, Tier 3 = baseXp * tierMod², ...
     * Average = baseXp * sum(tierMod^(i-1), i=1..6) / 6
     */
    static double avgXpAcrossTiers(double baseXp, Double tierModifier) {
        var mod = (tierModifier != null && tierModifier > 0) ? tierModifier : 1.0;
        if (mod == 1.0) return baseXp;
        var sum = 0.0;
        for (int i = 0; i < NUM_TIERS; i++) {
            sum += Math.pow(mod, i);
        }
        return baseXp * sum / NUM_TIERS;
    }

    /**
     * Computes the weighted average XP rate from a list of (standaloneXpRate, frequency) pairs.
     * Uses frequency as weight: players spend time on actions proportionally to their frequency.
     * This models the fact that a player can only perform one action at a time.
     * Adding more actions does not inflate the total — it only shifts the average.
     */
    static double weightedAverageXpRate(List<double[]> rateFreqPairs) {
        var totalWeight = 0.0;
        var weightedSum = 0.0;
        for (var pair : rateFreqPairs) {
            var rate = pair[0];
            var freq = pair[1];
            weightedSum += freq * rate;
            totalWeight += freq;
        }
        return totalWeight > 0 ? weightedSum / totalWeight : 0.0;
    }

    private void checkSkillXpProgression(List<BalanceIssue> issues, List<SkillDTO> allSkills, List<SkillActionDTO> allActions) {
        var actionsBySkill = allActions.stream()
                .filter(a -> a.skillId() != null && a.baseXp() != null && a.baseXp() > 0
                        && a.usageFrequency() != null && a.usageFrequency() > 0)
                .collect(Collectors.groupingBy(SkillActionDTO::skillId));

        for (var skill : allSkills) {
            var actions = actionsBySkill.get(skill.id());
            if (actions == null || actions.isEmpty()) continue;

            // Weighted average: each action's standalone skill XP/h, weighted by frequency.
            // Standalone rate = avgXpAcrossTiers * 0.70 * actionsPerHour(freq).
            // The player can only do one action at a time, so we average instead of summing.
            var rateFreqPairs = actions.stream()
                    .map(a -> new double[]{
                            avgXpAcrossTiers(a.baseXp(), a.tierModifier()) * 0.70
                                    * frequencyToActionsPerHour(a.usageFrequency()),
                            a.usageFrequency()})
                    .toList();
            var xpPerHour = weightedAverageXpRate(rateFreqPairs);
            if (xpPerHour <= 0) continue;

            var hoursToMax = SKILL_LVL100_XP / xpPerHour;

            if (hoursToMax < SKILL_MIN_HOURS) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_XP_PROGRESSION_FAST,
                        "Skill '%s' levels too fast: ~%.1fh to lvl 100 (target: %.0f-%.0fh). XP/hour: %.0f"
                                .formatted(skill.name(), hoursToMax, SKILL_MIN_HOURS, SKILL_MAX_HOURS, xpPerHour),
                        skill.id(), SKILL));
            } else if (hoursToMax > SKILL_MAX_HOURS) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_XP_PROGRESSION_SLOW,
                        "Skill '%s' levels too slowly: ~%.1fh to lvl 100 (target: %.0f-%.0fh). XP/hour: %.0f"
                                .formatted(skill.name(), hoursToMax, SKILL_MIN_HOURS, SKILL_MAX_HOURS, xpPerHour),
                        skill.id(), SKILL));
            }
        }
    }

    private void checkCharacteristicTooFewActions(List<BalanceIssue> issues, List<SkillActionDTO> allActions, List<CharacteristicDTO> allCharacteristics) {
        var countByChar = allActions.stream()
                .filter(a -> a.distributions() != null)
                .flatMap(a -> a.distributions().stream())
                .filter(d -> d.characteristicId() != null)
                .collect(Collectors.groupingBy(ActionCharacteristicDistributionDTO::characteristicId, Collectors.counting()));

        var charMap = allCharacteristics.stream().collect(Collectors.toMap(CharacteristicDTO::id, c -> c));
        for (var entry : countByChar.entrySet()) {
            var c = charMap.get(entry.getKey());
            if (c == null || NBR_CODE.equals(c.code())) continue;
            if (entry.getValue() > 0 && entry.getValue() < 3) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_TOO_FEW_ACTIONS,
                        "Characteristic '%s' (%s) has only %d action(s) distributing XP to it — at least 3 recommended"
                                .formatted(c.name(), c.code(), entry.getValue()),
                        c.id(), CHARACTERISTIC));
            }
        }
    }

    private void checkCharacteristicXpProgression(List<BalanceIssue> issues, List<SkillActionDTO> allActions, List<CharacteristicDTO> allCharacteristics) {
        var charMap = allCharacteristics.stream().collect(Collectors.toMap(CharacteristicDTO::id, c -> c));

        // Collect per-characteristic: list of (standaloneCharXpRate, freq) pairs from contributing actions
        var charRateFreqPairs = new HashMap<Long, List<double[]>>();

        for (var action : allActions) {
            if (action.distributions() == null || action.baseXp() == null || action.baseXp() <= 0
                    || action.usageFrequency() == null || action.usageFrequency() <= 0) continue;
            var avgTierXp = avgXpAcrossTiers(action.baseXp(), action.tierModifier());
            var charXpPool = avgTierXp * 0.30;
            for (var dist : action.distributions()) {
                if (dist.characteristicId() == null) continue;
                var pct = dist.percentage() != null ? dist.percentage() : 0.0;
                var xpPerExec = charXpPool * (pct / 100.0);
                // Standalone rate = XP this action would give per hour if done full-time
                var standaloneRate = xpPerExec * frequencyToActionsPerHour(action.usageFrequency());
                charRateFreqPairs.computeIfAbsent(dist.characteristicId(), _ -> new ArrayList<>())
                        .add(new double[]{standaloneRate, action.usageFrequency()});
            }
        }

        for (var entry : charRateFreqPairs.entrySet()) {
            var c = charMap.get(entry.getKey());
            if (c == null || NBR_CODE.equals(c.code())) continue;

            var pairs = entry.getValue();
            if (pairs.isEmpty()) continue;

            // Weighted average: player can only do one action at a time.
            // Each action's standalone char XP/h is weighted by its frequency.
            var xpPerHour = weightedAverageXpRate(pairs);
            if (xpPerHour <= 0) continue;

            var hoursToMax = CHAR_LVL100_XP / xpPerHour;

            if (hoursToMax < CHAR_MIN_HOURS) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_XP_PROGRESSION_FAST,
                        "Characteristic '%s' (%s) levels too fast: ~%.1fh to lvl 100 (target: %.0f-%.0fh). XP/hour: %.0f"
                                .formatted(c.name(), c.code(), hoursToMax, CHAR_MIN_HOURS, CHAR_MAX_HOURS, xpPerHour),
                        c.id(), CHARACTERISTIC));
            } else if (hoursToMax > CHAR_MAX_HOURS) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_XP_PROGRESSION_SLOW,
                        "Characteristic '%s' (%s) levels too slowly: ~%.1fh to lvl 100 (target: %.0f-%.0fh). XP/hour: %.0f"
                                .formatted(c.name(), c.code(), hoursToMax, CHAR_MIN_HOURS, CHAR_MAX_HOURS, xpPerHour),
                        c.id(), CHARACTERISTIC));
            }
        }
    }

    private void checkCategoryEmpty(List<BalanceIssue> issues, List<SkillDTO> allSkills) {
        var usedCategories = allSkills.stream()
                .map(SkillDTO::category)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        for (var cat : SkillCategory.values()) {
            if (!usedCategories.contains(cat.name())) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CATEGORY_EMPTY,
                        "Category '%s' has no skills assigned".formatted(cat.getDisplayName()),
                        null, SKILL));
            }
        }
    }

    private void checkCategoryImbalanced(List<BalanceIssue> issues, List<SkillDTO> allSkills) {
        var countByCategory = allSkills.stream()
                .filter(s -> s.category() != null)
                .collect(Collectors.groupingBy(SkillDTO::category, Collectors.counting()));

        if (countByCategory.size() < 2) return;
        var avg = countByCategory.values().stream().mapToLong(Long::longValue).average().orElse(0);
        if (avg == 0) return;

        for (var entry : countByCategory.entrySet()) {
            var ratio = entry.getValue() / avg;
            if (ratio > 2.0 || ratio < 0.5) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CATEGORY_IMBALANCED,
                        "Category '%s' has %d skills (avg: %.1f) — significantly imbalanced".formatted(entry.getKey(), entry.getValue(), avg),
                        null, SKILL));
            }
        }
    }

    private void checkResearchNoSkill(List<BalanceIssue> issues, List<ResearchDTO> allResearches) {
        allResearches.stream()
                .filter(r -> r.skillId() == null)
                .forEach(r -> issues.add(new BalanceIssue(
                        BalanceIssueType.RESEARCH_NO_SKILL,
                        "Research '%s' has no skill assigned".formatted(r.name()),
                        r.id(), RESEARCH)));
    }

    private void checkItemNoMaterials(List<BalanceIssue> issues) {
        itemService.findAll().stream()
                .filter(i -> i.materialIds() == null || i.materialIds().isEmpty())
                .forEach(item -> issues.add(new BalanceIssue(
                        BalanceIssueType.ITEM_NO_MATERIALS,
                        "Item '%s' has no materials assigned".formatted(item.name()),
                        item.id(), "Item")));
    }

    public BalanceStatistics getStatistics() {
        var researches = researchService.findAll();
        var items = itemService.findAll();
        var skills = skillService.findAll();
        var characteristics = characteristicService.findAll();
        var abilities = abilityService.findAll();
        var actions = skillActionService.findAll();

        var avgWeight = researches.stream().mapToDouble(this::calculateGameplayWeight).average().orElse(0.0);
        var avgItems = researches.stream().mapToInt(ResearchDTO::unlockedItemCount).average().orElse(0.0);
        var avgPrereqs = researches.stream().mapToInt(r -> r.prerequisiteIds().size()).average().orElse(0.0);

        return new BalanceStatistics(
                researches.size(), items.size(),
                avgWeight, avgItems, avgPrereqs,
                findIsolatedResearches().size(),
                findOrphanItems().size(),
                skills.size(), characteristics.size(),
                abilities.size(), actions.size()
        );
    }

    public record BalanceIssue(
            BalanceIssueType type,
            String message,
            Long entityId,
            String entityType
    ) {}

    public Map<String, Long> getSkillCountByCategory() {
        return skillService.findAll().stream()
                .filter(s -> s.category() != null)
                .collect(Collectors.groupingBy(SkillDTO::category, Collectors.counting()));
    }

    public Map<String, Long> getSkillCountPerCharacteristic() {
        return skillService.findAll().stream()
                .filter(s -> s.characteristicLinks() != null)
                .flatMap(s -> s.characteristicLinks().stream())
                .collect(Collectors.groupingBy(
                        l -> l.characteristicCode() != null ? l.characteristicCode() : "?",
                        Collectors.counting()));
    }

    public Map<String, Double> getAbilityCompletenessPerSkill() {
        return skillService.findAll().stream()
                .collect(Collectors.toMap(
                        SkillDTO::name,
                        s -> s.abilityCount() * 10.0,
                        (a, _) -> a));
    }

    public Map<String, Long> getActionCountPerSkill() {
        return skillActionService.findAll().stream()
                .filter(a -> a.skillName() != null)
                .collect(Collectors.groupingBy(SkillActionDTO::skillName, Collectors.counting()));
    }

    public Map<String, Double> getAvgSkillXpPerSkill() {
        var actionsBySkill = skillActionService.findAll().stream()
                .filter(a -> a.skillName() != null && a.baseXp() != null
                        && a.usageFrequency() != null && a.usageFrequency() > 0)
                .collect(Collectors.groupingBy(SkillActionDTO::skillName));

        var result = new HashMap<String, Double>();
        for (var entry : actionsBySkill.entrySet()) {
            var pairs = entry.getValue().stream()
                    .map(a -> new double[]{
                            avgXpAcrossTiers(a.baseXp(), a.tierModifier()) * 0.70
                                    * frequencyToActionsPerHour(a.usageFrequency()),
                            a.usageFrequency()})
                    .toList();
            result.put(entry.getKey(), weightedAverageXpRate(pairs));
        }
        return result;
    }

    public Map<String, Long> getActionCountPerCharacteristic() {
        return skillActionService.findAll().stream()
                .filter(a -> a.distributions() != null)
                .flatMap(a -> a.distributions().stream())
                .filter(d -> d.characteristicCode() != null && !d.characteristicCode().isEmpty())
                .collect(Collectors.groupingBy(
                        ActionCharacteristicDistributionDTO::characteristicCode,
                        Collectors.counting()));
    }

    public Map<String, Double> getAvgCharacteristicXpPerCharacteristic() {
        var allActions = skillActionService.findAll();
        var charRateFreqPairs = new HashMap<String, List<double[]>>();

        for (var action : allActions) {
            if (action.distributions() == null || action.baseXp() == null
                    || action.usageFrequency() == null || action.usageFrequency() <= 0) continue;
            var charXpPool = avgXpAcrossTiers(action.baseXp(), action.tierModifier()) * 0.30;
            var actionsPerHour = frequencyToActionsPerHour(action.usageFrequency());
            for (var dist : action.distributions()) {
                if (dist.characteristicCode() == null || dist.characteristicCode().isEmpty()) continue;
                var pct = dist.percentage() != null ? dist.percentage() : 0.0;
                var standaloneRate = charXpPool * (pct / 100.0) * actionsPerHour;
                charRateFreqPairs.computeIfAbsent(dist.characteristicCode(), _ -> new ArrayList<>())
                        .add(new double[]{standaloneRate, action.usageFrequency()});
            }
        }

        var result = new HashMap<String, Double>();
        for (var entry : charRateFreqPairs.entrySet()) {
            result.put(entry.getKey(), weightedAverageXpRate(entry.getValue()));
        }
        return result;
    }

    public Map<String, Long> getMaterialUsageCount() {
        return itemService.findAll().stream()
                .filter(i -> i.materialNames() != null)
                .flatMap(i -> i.materialNames().stream())
                .collect(Collectors.groupingBy(n -> n, Collectors.counting()));
    }

    public Map<Integer, Long> getAbilityCountPerUnlockLevel() {
        return abilityService.findAll().stream()
                .filter(a -> a.unlockLevel() != null)
                .collect(Collectors.groupingBy(
                        a -> ((a.unlockLevel() - 1) / 10) * 10 + 1,
                        Collectors.counting()));
    }

    public enum BalanceIssueType {
        ISOLATED_RESEARCH,
        ORPHAN_ITEM,
        TIER_GAP,
        OVERPOWERED,
        PROGRESSION_BREAK,
        TIER_PREREQUISITE_VIOLATION,
        ITEM_TIER_GAP,
        HIGH_WEIGHT,
        SKILL_NO_CHARACTERISTICS,
        SKILL_NO_CATEGORY,
        SKILL_CHARACTERISTICS_WEIGHT_INVALID,
        SKILL_TOO_MANY_CHARACTERISTICS,
        SKILL_NO_ABILITIES,
        SKILL_INCOMPLETE_ABILITIES,
        SKILL_ABILITY_LEVEL_GAP,
        SKILL_NO_ACTIONS,
        UNUSED_CHARACTERISTIC,
        CHARACTERISTIC_OVERUSED,
        CHARACTERISTIC_UNDERUSED,
        CHARACTERISTIC_NO_ABILITIES,
        CHARACTERISTIC_ABILITY_OVERLOADED,
        CHARACTERISTIC_ABILITY_UNDERLOADED,
        CHARACTERISTIC_NO_ACTIONS,
        CHARACTERISTIC_ACTION_OVERLOADED,
        CHARACTERISTIC_ACTION_UNDERLOADED,
        ACTION_NO_DISTRIBUTION,
        ACTION_DISTRIBUTION_INVALID,
        ACTION_NO_XP,
        ACTION_DISTRIBUTION_UNLINKED_CHAR,
        SKILL_XP_IMBALANCE,
        ACTION_XP_RATE_TOO_HIGH,
        ACTION_XP_RATE_TOO_LOW,
        ACTION_XP_TOO_HIGH_FOR_FREQUENCY,
        SKILL_TOO_FEW_ACTIONS,
        SKILL_XP_PROGRESSION_FAST,
        SKILL_XP_PROGRESSION_SLOW,
        CHARACTERISTIC_TOO_FEW_ACTIONS,
        CHARACTERISTIC_XP_PROGRESSION_FAST,
        CHARACTERISTIC_XP_PROGRESSION_SLOW,
        CATEGORY_EMPTY,
        CATEGORY_IMBALANCED,
        RESEARCH_NO_SKILL,
        ITEM_NO_MATERIALS
    }

    public record BalanceStatistics(
            int totalResearches,
            int totalItems,
            double averageGameplayWeight,
            double averageItemsPerResearch,
            double averagePrerequisites,
            int isolatedResearches,
            int orphanItems,
            int totalSkills,
            int totalCharacteristics,
            int totalAbilities,
            int totalActions
    ) {}
}
