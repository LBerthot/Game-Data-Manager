package com.gamedata.service;

import com.gamedata.domain.DomainRules;
import com.gamedata.domain.GameplayWeights;
import com.gamedata.domain.dto.*;
import com.gamedata.domain.entity.Ability;
import com.gamedata.domain.entity.SkillCategory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BalancingService {

    public static final String RESEARCH = "Research";
    public static final String SKILL = "Skill";
    public static final String CHARACTERISTIC = "Characteristic";
    public static final String ACTION = "Action";
    public static final String ITEM = "Item";

    private static final String NBR_CODE = "NBR";

    private static final double SKILL_LVL100_XP = 290_000.0;
    private static final double CHAR_LVL100_XP = 900_000.0;
    private static final double SKILL_MIN_HOURS = 40.0;
    private static final double SKILL_MAX_HOURS = 80.0;
    private static final double CHAR_MIN_HOURS = 120.0;
    private static final double CHAR_MAX_HOURS = 160.0;

    /** Share of an action's XP going to its skill; the remainder feeds characteristics. */
    private static final double SKILL_XP_SHARE = 0.70;
    private static final double CHARACTERISTIC_XP_SHARE = 0.30;
    private static final double DISTRIBUTION_TARGET = 100.0;
    private static final double DISTRIBUTION_TOLERANCE = 0.01;

    private static final double HIGH_WEIGHT_THRESHOLD = 50.0;
    private static final int MAX_ITEM_RESEARCH_TIER_GAP = 1;
    private static final int MAX_ABILITY_LEVEL_GAP = 20;
    private static final int MAX_RECOMMENDED_CHARACTERISTICS = 5;
    private static final int MIN_RECOMMENDED_ACTIONS = 3;
    private static final int MIN_RECOMMENDED_LINKED_SKILLS = 2;
    private static final double CHARACTERISTIC_OVERUSED_SHARE = 0.8;
    private static final double IMBALANCE_HIGH_RATIO = 2.0;
    private static final double IMBALANCE_LOW_RATIO = 0.5;
    private static final double XP_RATE_HIGH_RATIO = 3.5;
    private static final double XP_RATE_LOW_RATIO = 0.25;
    private static final double SKILL_ACTION_RATE_MAX_RATIO = 10.0;
    private static final int HIGH_FREQUENCY_THRESHOLD = 3;

    private final ResearchService researchService;
    private final ItemService itemService;
    private final SkillService skillService;
    private final CharacteristicService characteristicService;
    private final AbilityService abilityService;
    private final SkillActionService skillActionService;

    public double calculateGameplayWeight(ResearchDTO research, List<ResearchDTO> allResearches) {
        long childCount = allResearches.stream()
                .filter(r -> r.prerequisiteIds() != null && r.prerequisiteIds().contains(research.id()))
                .count();
        return GameplayWeights.of(research.unlockedItemCount(), childCount);
    }

    @Transactional(readOnly = true)
    public Map<Integer, Long> getResearchCountByTier() {
        return researchService.findAll().stream().collect(Collectors.groupingBy(ResearchDTO::tier, Collectors.counting()));
    }

    @Transactional(readOnly = true)
    public Map<Integer, Long> getItemCountByTier() {
        return itemService.findAll().stream().collect(Collectors.groupingBy(ItemDTO::tier, Collectors.counting()));
    }

    @Transactional(readOnly = true)
    public Map<String, Long> getItemCountByType() {
        return itemService.findAll().stream().collect(Collectors.groupingBy(ItemDTO::type, Collectors.counting()));
    }

    @Transactional(readOnly = true)
    public Map<String, Long> getWeightDistribution() {
        var allResearches = researchService.findAll();
        return allResearches.stream().collect(Collectors.groupingBy(r -> classifyWeight(calculateGameplayWeight(r, allResearches)), Collectors.counting()));
    }

    private static String classifyWeight(double weight) {
        if (weight == 0) return "0";
        if (weight <= 10) return "1-10";
        if (weight <= 25) return "11-25";
        if (weight <= 50) return "26-50";
        return "50+";
    }

    @Transactional(readOnly = true)
    public List<ResearchDTO> findIsolatedResearches() {
        return researchService.findIsolatedResearches();
    }

    @Transactional(readOnly = true)
    public List<ItemDTO> findOrphanItems() {
        return itemService.findItemsWithoutResearch();
    }

    @Transactional(readOnly = true)
    public List<ResearchDTO> findOverpoweredResearches(double weightThreshold) {
        var allResearches = researchService.findAll();
        return allResearches.stream()
                .filter(r -> calculateGameplayWeight(r, allResearches) > weightThreshold)
                .sorted(Comparator.comparingDouble((ResearchDTO r) -> calculateGameplayWeight(r, allResearches)).reversed())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BalanceIssue> analyzeBalance() {
        var issues = new ArrayList<BalanceIssue>();
        var allResearches = researchService.findAll();
        var allItems = itemService.findAll();
        var allSkills = skillService.findAll();
        var allActions = skillActionService.findAll();
        var allCharacteristics = characteristicService.findAll();
        var allAbilities = abilityService.findAll();
        var researchMap = allResearches.stream().collect(Collectors.toMap(ResearchDTO::id, r -> r));

        checkIsolatedResearches(issues, allResearches);
        checkOrphanItems(issues, allItems);
        checkTierGaps(issues, allResearches);
        checkPrerequisiteTierViolations(issues, allResearches, researchMap);
        checkItemTierGaps(issues, allItems, researchMap);
        checkHighWeightResearches(issues, allResearches);
        checkSkillsWithoutCharacteristics(issues, allSkills);
        checkSkillsWithoutCategory(issues, allSkills);
        checkSkillCharacteristicsWeightInvalid(issues, allSkills);
        checkSkillTooManyCharacteristics(issues, allSkills);
        checkSkillsWithoutAbilities(issues, allSkills);
        checkSkillIncompleteAbilities(issues, allSkills);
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
        checkItemNoMaterials(issues, allItems);

        return issues;
    }

    // --- Research checks ---

    private static boolean isIsolated(ResearchDTO research) {
        var noPrerequisites = research.prerequisiteIds() == null || research.prerequisiteIds().isEmpty();
        return noPrerequisites && research.unlockedItemCount() == 0;
    }

    private void checkIsolatedResearches(List<BalanceIssue> issues, List<ResearchDTO> allResearches) {
        allResearches.stream()
                .filter(BalancingService::isIsolated)
                .forEach(research -> issues.add(new BalanceIssue(
                        BalanceIssueType.ISOLATED_RESEARCH,
                        "Research '%s' has no prerequisites and unlocks no items".formatted(research.name()),
                        research.id(), RESEARCH)));
    }

    private void checkOrphanItems(List<BalanceIssue> issues, List<ItemDTO> allItems) {
        allItems.stream()
                .filter(item -> item.researchId() == null)
                .forEach(item -> issues.add(new BalanceIssue(
                        BalanceIssueType.ORPHAN_ITEM,
                        "Item '%s' is not linked to any research".formatted(item.name()),
                        item.id(), ITEM)));
    }

    private void checkTierGaps(List<BalanceIssue> issues, List<ResearchDTO> allResearches) {
        var tiersWithResearch = allResearches.stream().map(ResearchDTO::tier).collect(Collectors.toSet());
        for (int tier = DomainRules.MIN_TIER; tier <= DomainRules.MAX_TIER; tier++) {
            if (!tiersWithResearch.contains(tier)) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.TIER_GAP,
                        "No researches found for tier %d".formatted(tier),
                        null, RESEARCH));
            }
        }
    }

    private void checkPrerequisiteTierViolations(List<BalanceIssue> issues, List<ResearchDTO> allResearches, Map<Long, ResearchDTO> researchMap) {
        for (var research : allResearches) {
            if (research.prerequisiteIds() == null) continue;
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

    private void checkItemTierGaps(List<BalanceIssue> issues, List<ItemDTO> allItems, Map<Long, ResearchDTO> researchMap) {
        for (var item : allItems) {
            var researchId = item.researchId();
            if (researchId == null) continue;
            var research = researchMap.get(researchId);
            if (research == null) continue;
            var tierDiff = Math.abs(item.tier() - research.tier());
            if (tierDiff > MAX_ITEM_RESEARCH_TIER_GAP) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.ITEM_TIER_GAP,
                        "Item '%s' (T%d) has tier gap of %d with research '%s' (T%d)".formatted(item.name(), item.tier(), tierDiff, research.name(), research.tier()),
                        item.id(), ITEM));
            }
        }
    }

    private void checkHighWeightResearches(List<BalanceIssue> issues, List<ResearchDTO> allResearches) {
        for (var research : allResearches) {
            var weight = calculateGameplayWeight(research, allResearches);
            if (weight > HIGH_WEIGHT_THRESHOLD) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.HIGH_WEIGHT,
                        "Research '%s' has high gameplay weight: %.1f".formatted(research.name(), weight),
                        research.id(), RESEARCH));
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

    // --- Skill checks ---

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
            if (Math.abs(totalWeight - DISTRIBUTION_TARGET) > DISTRIBUTION_TOLERANCE) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_CHARACTERISTICS_WEIGHT_INVALID,
                        "Skill '%s' characteristic weights total %.1f%% (should be %.0f%%)".formatted(skill.name(), totalWeight, DISTRIBUTION_TARGET),
                        skill.id(), SKILL));
            }
        }
    }

    private void checkSkillTooManyCharacteristics(List<BalanceIssue> issues, List<SkillDTO> allSkills) {
        allSkills.stream()
                .filter(s -> s.characteristicLinks() != null && s.characteristicLinks().size() > MAX_RECOMMENDED_CHARACTERISTICS)
                .forEach(skill -> issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_TOO_MANY_CHARACTERISTICS,
                        "Skill '%s' has %d linked characteristics (max recommended: %d)".formatted(skill.name(), skill.characteristicLinks().size(), MAX_RECOMMENDED_CHARACTERISTICS),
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
                .filter(s -> s.abilityCount() > 0 && s.abilityCount() < Ability.MAX_PER_SKILL)
                .forEach(skill -> issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_INCOMPLETE_ABILITIES,
                        "Skill '%s' has %d/%d abilities defined".formatted(skill.name(), skill.abilityCount(), Ability.MAX_PER_SKILL),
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
                if (gap > MAX_ABILITY_LEVEL_GAP) {
                    issues.add(new BalanceIssue(
                            BalanceIssueType.SKILL_ABILITY_LEVEL_GAP,
                            "Skill '%s' has ability level gap of %d between levels %d and %d".formatted(sorted.get(i).skillName(), gap, sorted.get(i - 1).unlockLevel(), sorted.get(i).unlockLevel()),
                            entry.getKey(), SKILL));
                }
            }
        }
    }

    private void checkSkillsWithoutActions(List<BalanceIssue> issues, List<SkillDTO> allSkills, List<SkillActionDTO> allActions) {
        var skillIdsWithActions = allActions.stream().map(SkillActionDTO::skillId).collect(Collectors.toSet());

        allSkills.stream()
                .filter(s -> !skillIdsWithActions.contains(s.id()))
                .forEach(skill -> issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_NO_ACTIONS,
                        "Skill '%s' has no actions defined".formatted(skill.name()),
                        skill.id(), SKILL)));
    }

    private void checkSkillTooFewActions(List<BalanceIssue> issues, List<SkillDTO> allSkills, List<SkillActionDTO> allActions) {
        var actionsBySkill = allActions.stream()
                .filter(a -> a.skillId() != null)
                .collect(Collectors.groupingBy(SkillActionDTO::skillId, Collectors.counting()));

        for (var skill : allSkills) {
            var count = actionsBySkill.getOrDefault(skill.id(), 0L);
            if (count > 0 && count < MIN_RECOMMENDED_ACTIONS) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_TOO_FEW_ACTIONS,
                        "Skill '%s' has only %d action(s) — at least %d recommended for balanced progression".formatted(skill.name(), count, MIN_RECOMMENDED_ACTIONS),
                        skill.id(), SKILL));
            }
        }
    }

    private void checkSkillXpImbalance(List<BalanceIssue> issues, List<SkillActionDTO> allActions) {
        var actionsBySkill = allActions.stream()
                .filter(a -> a.baseXp() != null && a.baseXp() > 0 && a.skillId() != null && a.usageFrequency() != null && a.usageFrequency() > 0)
                .collect(Collectors.groupingBy(SkillActionDTO::skillId));

        for (var entry : actionsBySkill.entrySet()) {
            var actions = entry.getValue();
            var skillName = actions.getFirst().skillName();
            var effectiveRates = actions.stream().mapToDouble(BalancingService::standaloneTotalXpRate).sorted().toArray();
            if (effectiveRates.length >= 2) {
                var ratio = effectiveRates[effectiveRates.length - 1] / effectiveRates[0];
                if (ratio > SKILL_ACTION_RATE_MAX_RATIO) {
                    issues.add(new BalanceIssue(
                            BalanceIssueType.SKILL_XP_IMBALANCE,
                            "Skill '%s' has effective XP rate imbalance: min=%.0f, max=%.0f (ratio: %.1fx)".formatted(skillName, effectiveRates[0], effectiveRates[effectiveRates.length - 1], ratio),
                            entry.getKey(), SKILL));
                }
            }
        }
    }

    private void checkSkillXpProgression(List<BalanceIssue> issues, List<SkillDTO> allSkills, List<SkillActionDTO> allActions) {
        var actionsBySkill = allActions.stream()
                .filter(a -> a.skillId() != null && a.baseXp() != null && a.baseXp() > 0 && a.usageFrequency() != null && a.usageFrequency() > 0)
                .collect(Collectors.groupingBy(SkillActionDTO::skillId));

        for (var skill : allSkills) {
            var actions = actionsBySkill.get(skill.id());
            if (actions == null || actions.isEmpty()) continue;

            // Weighted average: each action's standalone skill XP/h, weighted by frequency.
            // The player can only do one action at a time, so we average instead of summing.
            var rateFreqPairs = actions.stream().map(a -> new double[]{standaloneSkillXpRate(a), a.usageFrequency()}).toList();
            var xpPerHour = weightedAverageXpRate(rateFreqPairs);
            if (xpPerHour <= 0) continue;

            var hoursToMax = SKILL_LVL100_XP / xpPerHour;

            if (hoursToMax < SKILL_MIN_HOURS) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_XP_PROGRESSION_FAST,
                        "Skill '%s' levels too fast: ~%.1fh to lvl 100 (target: %.0f-%.0fh). XP/hour: %.0f".formatted(skill.name(), hoursToMax, SKILL_MIN_HOURS, SKILL_MAX_HOURS, xpPerHour),
                        skill.id(), SKILL));
            } else if (hoursToMax > SKILL_MAX_HOURS) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.SKILL_XP_PROGRESSION_SLOW,
                        "Skill '%s' levels too slowly: ~%.1fh to lvl 100 (target: %.0f-%.0fh). XP/hour: %.0f".formatted(skill.name(), hoursToMax, SKILL_MIN_HOURS, SKILL_MAX_HOURS, xpPerHour),
                        skill.id(), SKILL));
            }
        }
    }

    private void checkCategoryEmpty(List<BalanceIssue> issues, List<SkillDTO> allSkills) {
        var usedCategories = allSkills.stream().map(SkillDTO::category).filter(Objects::nonNull).collect(Collectors.toSet());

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
            if (ratio > IMBALANCE_HIGH_RATIO || ratio < IMBALANCE_LOW_RATIO) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CATEGORY_IMBALANCED,
                        "Category '%s' has %d skills (avg: %.1f) — significantly imbalanced".formatted(entry.getKey(), entry.getValue(), avg),
                        null, SKILL));
            }
        }
    }

    // --- Characteristic checks ---

    private static Map<Long, Long> countLinkedSkillsPerCharacteristic(List<SkillDTO> allSkills) {
        var counts = new HashMap<Long, Long>();
        allSkills.stream()
                .filter(s -> s.characteristicLinks() != null)
                .flatMap(s -> s.characteristicLinks().stream())
                .forEach(l -> counts.merge(l.characteristicId(), 1L, Long::sum));
        return counts;
    }

    private static Map<Long, Long> countDistributionsPerCharacteristic(List<SkillActionDTO> allActions) {
        return allActions.stream()
                .filter(a -> a.distributions() != null)
                .flatMap(a -> a.distributions().stream())
                .filter(d -> d.characteristicId() != null)
                .collect(Collectors.groupingBy(ActionCharacteristicDistributionDTO::characteristicId, Collectors.counting()));
    }

    private void checkUnusedCharacteristics(List<BalanceIssue> issues, List<SkillDTO> allSkills, List<CharacteristicDTO> allCharacteristics) {
        var usedCharacteristicIds = countLinkedSkillsPerCharacteristic(allSkills).keySet();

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
        var charUsageCount = countLinkedSkillsPerCharacteristic(allSkills);

        var threshold = (long) Math.ceil(allSkills.size() * CHARACTERISTIC_OVERUSED_SHARE);
        for (var c : allCharacteristics) {
            if (NBR_CODE.equals(c.code())) continue;
            var count = charUsageCount.getOrDefault(c.id(), 0L);
            if (count >= threshold) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_OVERUSED,
                        "Characteristic '%s' (%s) is linked to %d/%d skills (>%.0f%%)".formatted(c.name(), c.code(), count, allSkills.size(), CHARACTERISTIC_OVERUSED_SHARE * 100),
                        c.id(), CHARACTERISTIC));
            }
        }
    }

    private void checkCharacteristicUnderused(List<BalanceIssue> issues, List<SkillDTO> allSkills, List<CharacteristicDTO> allCharacteristics) {
        var charUsageCount = countLinkedSkillsPerCharacteristic(allSkills);

        for (var c : allCharacteristics) {
            if (NBR_CODE.equals(c.code())) continue;
            var count = charUsageCount.getOrDefault(c.id(), 0L);
            if (count > 0 && count < MIN_RECOMMENDED_LINKED_SKILLS) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_UNDERUSED,
                        "Characteristic '%s' (%s) is linked to only %d skill(s) (recommended: >= %d)".formatted(c.name(), c.code(), count, MIN_RECOMMENDED_LINKED_SKILLS),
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
            if (ratio > IMBALANCE_HIGH_RATIO) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_ABILITY_OVERLOADED,
                        "Characteristic '%s' (%s) has %d abilities (avg: %.1f) — significantly more than others".formatted(c.name(), c.code(), entry.getValue(), avg),
                        c.id(), CHARACTERISTIC));
            } else if (ratio < IMBALANCE_LOW_RATIO) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_ABILITY_UNDERLOADED,
                        "Characteristic '%s' (%s) has %d abilities (avg: %.1f) — significantly fewer than others".formatted(c.name(), c.code(), entry.getValue(), avg),
                        c.id(), CHARACTERISTIC));
            }
        }
    }

    private void checkCharacteristicNoActions(List<BalanceIssue> issues, List<SkillActionDTO> allActions, List<CharacteristicDTO> allCharacteristics) {
        var charIdsWithActions = countDistributionsPerCharacteristic(allActions).keySet();

        allCharacteristics.stream()
                .filter(c -> !NBR_CODE.equals(c.code()))
                .filter(c -> !charIdsWithActions.contains(c.id()))
                .forEach(c -> issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_NO_ACTIONS,
                        "Characteristic '%s' (%s) has no actions distributing XP to it".formatted(c.name(), c.code()),
                        c.id(), CHARACTERISTIC)));
    }

    private void checkCharacteristicActionImbalance(List<BalanceIssue> issues, List<SkillActionDTO> allActions, List<CharacteristicDTO> allCharacteristics) {
        var countByChar = countDistributionsPerCharacteristic(allActions);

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
            if (ratio > IMBALANCE_HIGH_RATIO) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_ACTION_OVERLOADED,
                        "Characteristic '%s' (%s) receives XP from %d action distributions (avg: %.1f) — significantly more than others".formatted(c.name(), c.code(), entry.getValue(), avg),
                        c.id(), CHARACTERISTIC));
            } else if (ratio < IMBALANCE_LOW_RATIO) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_ACTION_UNDERLOADED,
                        "Characteristic '%s' (%s) receives XP from %d action distributions (avg: %.1f) — significantly fewer than others".formatted(c.name(), c.code(), entry.getValue(), avg),
                        c.id(), CHARACTERISTIC));
            }
        }
    }

    private void checkCharacteristicTooFewActions(List<BalanceIssue> issues, List<SkillActionDTO> allActions, List<CharacteristicDTO> allCharacteristics) {
        var countByChar = countDistributionsPerCharacteristic(allActions);

        var charMap = allCharacteristics.stream().collect(Collectors.toMap(CharacteristicDTO::id, c -> c));
        for (var entry : countByChar.entrySet()) {
            var c = charMap.get(entry.getKey());
            if (c == null || NBR_CODE.equals(c.code())) continue;
            if (entry.getValue() > 0 && entry.getValue() < MIN_RECOMMENDED_ACTIONS) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_TOO_FEW_ACTIONS,
                        "Characteristic '%s' (%s) has only %d action(s) distributing XP to it — at least %d recommended".formatted(c.name(), c.code(), entry.getValue(), MIN_RECOMMENDED_ACTIONS),
                        c.id(), CHARACTERISTIC));
            }
        }
    }

    private void checkCharacteristicXpProgression(List<BalanceIssue> issues, List<SkillActionDTO> allActions, List<CharacteristicDTO> allCharacteristics) {
        var charMap = allCharacteristics.stream().collect(Collectors.toMap(CharacteristicDTO::id, c -> c));

        var charRateFreqPairs = collectCharacteristicXpRates(allActions, ActionCharacteristicDistributionDTO::characteristicId);

        for (var entry : charRateFreqPairs.entrySet()) {
            var c = charMap.get(entry.getKey());
            if (c == null || NBR_CODE.equals(c.code())) continue;

            var pairs = entry.getValue();
            if (pairs.isEmpty()) continue;

            var xpPerHour = weightedAverageXpRate(pairs);
            if (xpPerHour <= 0) continue;

            var hoursToMax = CHAR_LVL100_XP / xpPerHour;

            if (hoursToMax < CHAR_MIN_HOURS) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_XP_PROGRESSION_FAST,
                        "Characteristic '%s' (%s) levels too fast: ~%.1fh to lvl 100 (target: %.0f-%.0fh). XP/hour: %.0f".formatted(c.name(), c.code(), hoursToMax, CHAR_MIN_HOURS, CHAR_MAX_HOURS, xpPerHour),
                        c.id(), CHARACTERISTIC));
            } else if (hoursToMax > CHAR_MAX_HOURS) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.CHARACTERISTIC_XP_PROGRESSION_SLOW,
                        "Characteristic '%s' (%s) levels too slowly: ~%.1fh to lvl 100 (target: %.0f-%.0fh). XP/hour: %.0f".formatted(c.name(), c.code(), hoursToMax, CHAR_MIN_HOURS, CHAR_MAX_HOURS, xpPerHour),
                        c.id(), CHARACTERISTIC));
            }
        }
    }

    // --- Action checks ---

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
            if (Math.abs(total - DISTRIBUTION_TARGET) > DISTRIBUTION_TOLERANCE) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.ACTION_DISTRIBUTION_INVALID,
                        "Action '%s' (skill: %s) XP distribution totals %.1f%% (should be %.0f%%)".formatted(action.name(), action.skillName(), total, DISTRIBUTION_TARGET),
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

    private void checkActionUsageXpBalance(List<BalanceIssue> issues, List<SkillActionDTO> allActions) {
        var validActions = allActions.stream()
                .filter(a -> a.baseXp() != null && a.baseXp() > 0 && a.usageFrequency() != null && a.usageFrequency() > 0)
                .toList();

        if (validActions.size() < 2) return;

        var effectiveRates = validActions.stream()
                .mapToDouble(BalancingService::standaloneTotalXpRate)
                .sorted().toArray();

        var avgRate = Arrays.stream(effectiveRates).average().orElse(0);
        if (avgRate == 0) return;

        for (var action : validActions) {
            var actionsPerHour = frequencyToActionsPerHour(action.usageFrequency());
            var rate = standaloneTotalXpRate(action);
            var deviationRatio = rate / avgRate;
            if (deviationRatio > XP_RATE_HIGH_RATIO) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.ACTION_XP_RATE_TOO_HIGH,
                        "Action '%s' effective XP/h (%.0f = avg tier XP %.0f × %.0f actions/h [freq %d]) is %.1fx the average (%.0f) — too rewarding".formatted(action.name(), rate, avgXpAcrossTiers(action.baseXp(), action.tierModifier()), actionsPerHour, action.usageFrequency(), deviationRatio, avgRate),
                        action.id(), ACTION));
            } else if (deviationRatio < XP_RATE_LOW_RATIO) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.ACTION_XP_RATE_TOO_LOW,
                        "Action '%s' effective XP/h (%.0f = avg tier XP %.0f × %.0f actions/h [freq %d]) is %.1fx the average (%.0f) — under-rewarding".formatted(action.name(), rate, avgXpAcrossTiers(action.baseXp(), action.tierModifier()), actionsPerHour, action.usageFrequency(), deviationRatio, avgRate),
                        action.id(), ACTION));
            }
        }
    }

    private void checkActionXpTooHighForFrequency(List<BalanceIssue> issues, List<SkillActionDTO> allActions) {
        // Warn when a high-frequency action gives too much XP per execution.
        // High-freq actions are performed very often, so even small XP adds up fast.
        // If a single action alone maxes a skill under the minimum target hours, it's too much.
        for (var action : allActions) {
            if (action.baseXp() == null || action.baseXp() <= 0 || action.usageFrequency() == null || action.usageFrequency() < HIGH_FREQUENCY_THRESHOLD) continue;
            var skillXpPerHour = standaloneSkillXpRate(action);
            if (skillXpPerHour > SKILL_LVL100_XP / SKILL_MIN_HOURS) {
                issues.add(new BalanceIssue(
                        BalanceIssueType.ACTION_XP_TOO_HIGH_FOR_FREQUENCY,
                        "Action '%s' (freq %d, ~%.0f/h) gives %.0f skill XP/h alone — would max a skill in ~%.0fh. Reduce base XP or frequency.".formatted(action.name(), action.usageFrequency(), frequencyToActionsPerHour(action.usageFrequency()), skillXpPerHour, SKILL_LVL100_XP / skillXpPerHour),
                        action.id(), ACTION));
            }
        }
    }

    // --- Item checks ---

    private void checkItemNoMaterials(List<BalanceIssue> issues, List<ItemDTO> allItems) {
        allItems.stream()
                .filter(i -> i.materialIds() == null || i.materialIds().isEmpty())
                .forEach(item -> issues.add(new BalanceIssue(
                        BalanceIssueType.ITEM_NO_MATERIALS,
                        "Item '%s' has no materials assigned".formatted(item.name()),
                        item.id(), ITEM)));
    }

    // --- XP rate model ---
    //
    // Maps usage frequency (1-5) to estimated actions per hour:
    //   1 = Very Rare    (~30 actions/hour, e.g., repairing a damaged block)
    //   2 = Rare         (~72 actions/hour)
    //   3 = Moderate     (~180 actions/hour)
    //   4 = Frequent     (~360 actions/hour)
    //   5 = Very Frequent (~720 actions/hour, e.g., placing building blocks, ~1 per 5s)
    // A high-frequency action with high XP causes very fast leveling.
    // A low-frequency action can afford higher XP per execution without breaking balance.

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
     * Average XP across all tiers for an action.
     * Tier 1 = baseXp, Tier 2 = baseXp * tierMod, Tier 3 = baseXp * tierMod², ...
     */
    static double avgXpAcrossTiers(double baseXp, Double tierModifier) {
        var mod = (tierModifier != null && tierModifier > 0) ? tierModifier : 1.0;
        if (mod == 1.0) return baseXp;
        var sum = 0.0;
        for (int i = 0; i < DomainRules.MAX_TIER; i++) {
            sum += Math.pow(mod, i);
        }
        return baseXp * sum / DomainRules.MAX_TIER;
    }

    /** Standalone XP/h of an action performed full-time, before the skill/characteristic split. */
    private static double standaloneTotalXpRate(SkillActionDTO action) {
        return avgXpAcrossTiers(action.baseXp(), action.tierModifier()) * frequencyToActionsPerHour(action.usageFrequency());
    }

    /** Standalone XP/h of an action performed full-time, skill portion only. */
    private static double standaloneSkillXpRate(SkillActionDTO action) {
        return standaloneTotalXpRate(action) * SKILL_XP_SHARE;
    }

    /** Standalone XP/h an action gives to a characteristic receiving {@code percentage}% of its pool. */
    private static double standaloneCharacteristicXpRate(SkillActionDTO action, double percentage) {
        return standaloneTotalXpRate(action) * CHARACTERISTIC_XP_SHARE * (percentage / DISTRIBUTION_TARGET);
    }

    /**
     * Weighted average XP rate from (standaloneXpRate, frequency) pairs.
     * Frequency is the weight: players spend time on actions proportionally to how
     * often they perform them, and can only perform one action at a time — adding
     * actions shifts the average instead of inflating the total.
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

    /** Per-key standalone characteristic XP/h pairs collected across all action distributions. */
    private static <K> Map<K, List<double[]>> collectCharacteristicXpRates(List<SkillActionDTO> allActions, Function<ActionCharacteristicDistributionDTO, K> keyExtractor) {
        var rateFreqPairs = new HashMap<K, List<double[]>>();
        for (var action : allActions) {
            if (action.distributions() == null || action.baseXp() == null || action.baseXp() <= 0 || action.usageFrequency() == null || action.usageFrequency() <= 0) continue;
            for (var dist : action.distributions()) {
                var key = keyExtractor.apply(dist);
                if (key == null) continue;
                var percentage = dist.percentage() != null ? dist.percentage() : 0.0;
                rateFreqPairs.computeIfAbsent(key, _ -> new ArrayList<>()).add(new double[]{standaloneCharacteristicXpRate(action, percentage), action.usageFrequency()});
            }
        }
        return rateFreqPairs;
    }

    // --- Aggregated statistics & chart data ---

    @Transactional(readOnly = true)
    public BalanceStatistics getStatistics() {
        var researches = researchService.findAll();
        var items = itemService.findAll();
        var skills = skillService.findAll();
        var characteristics = characteristicService.findAll();
        var abilities = abilityService.findAll();
        var actions = skillActionService.findAll();

        var avgWeight = researches.stream()
                .mapToDouble(r -> calculateGameplayWeight(r, researches))
                .average().orElse(0.0);
        var avgItems = researches.stream().mapToInt(ResearchDTO::unlockedItemCount).average().orElse(0.0);
        var avgPrereqs = researches.stream()
                .mapToInt(r -> r.prerequisiteIds() != null ? r.prerequisiteIds().size() : 0)
                .average().orElse(0.0);

        return new BalanceStatistics(
                researches.size(), items.size(),
                avgWeight, avgItems, avgPrereqs,
                (int) researches.stream().filter(BalancingService::isIsolated).count(),
                (int) items.stream().filter(i -> i.researchId() == null).count(),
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

    @Transactional(readOnly = true)
    public Map<String, Long> getSkillCountByCategory() {
        return skillService.findAll().stream()
                .filter(s -> s.category() != null)
                .collect(Collectors.groupingBy(SkillDTO::category, Collectors.counting()));
    }

    @Transactional(readOnly = true)
    public Map<String, Long> getSkillCountPerCharacteristic() {
        return skillService.findAll().stream()
                .filter(s -> s.characteristicLinks() != null)
                .flatMap(s -> s.characteristicLinks().stream())
                .collect(Collectors.groupingBy(
                        l -> l.characteristicCode() != null ? l.characteristicCode() : "?",
                        Collectors.counting()));
    }

    @Transactional(readOnly = true)
    public Map<String, Double> getAbilityCompletenessPerSkill() {
        return skillService.findAll().stream()
                .collect(Collectors.toMap(
                        SkillDTO::name,
                        s -> s.abilityCount() * 100.0 / Ability.MAX_PER_SKILL,
                        (a, _) -> a));
    }

    @Transactional(readOnly = true)
    public Map<String, Long> getActionCountPerSkill() {
        return skillActionService.findAll().stream()
                .filter(a -> a.skillName() != null)
                .collect(Collectors.groupingBy(SkillActionDTO::skillName, Collectors.counting()));
    }

    @Transactional(readOnly = true)
    public Map<String, Double> getAvgSkillXpPerSkill() {
        var actionsBySkill = skillActionService.findAll().stream()
                .filter(a -> a.skillName() != null && a.baseXp() != null && a.usageFrequency() != null && a.usageFrequency() > 0)
                .collect(Collectors.groupingBy(SkillActionDTO::skillName));

        var result = new HashMap<String, Double>();
        for (var entry : actionsBySkill.entrySet()) {
            var pairs = entry.getValue().stream()
                    .map(a -> new double[]{standaloneSkillXpRate(a), a.usageFrequency()})
                    .toList();
            result.put(entry.getKey(), weightedAverageXpRate(pairs));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Map<String, Long> getActionCountPerCharacteristic() {
        return skillActionService.findAll().stream()
                .filter(a -> a.distributions() != null)
                .flatMap(a -> a.distributions().stream())
                .filter(d -> d.characteristicCode() != null && !d.characteristicCode().isEmpty())
                .collect(Collectors.groupingBy(
                        ActionCharacteristicDistributionDTO::characteristicCode,
                        Collectors.counting()));
    }

    @Transactional(readOnly = true)
    public Map<String, Double> getAvgCharacteristicXpPerCharacteristic() {
        var allActions = skillActionService.findAll();
        var ratesByCode = collectCharacteristicXpRates(allActions, dist -> dist.characteristicCode() == null || dist.characteristicCode().isEmpty() ? null : dist.characteristicCode());

        var result = new HashMap<String, Double>();
        for (var entry : ratesByCode.entrySet()) {
            result.put(entry.getKey(), weightedAverageXpRate(entry.getValue()));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Map<String, Long> getMaterialUsageCount() {
        return itemService.findAll().stream()
                .filter(i -> i.materialNames() != null)
                .flatMap(i -> i.materialNames().stream())
                .collect(Collectors.groupingBy(n -> n, Collectors.counting()));
    }

    @Transactional(readOnly = true)
    public Map<Integer, Long> getAbilityCountPerUnlockLevel() {
        return abilityService.findAll().stream()
                .filter(a -> a.unlockLevel() != null)
                .collect(Collectors.groupingBy(
                        a -> ((a.unlockLevel() - 1) / Ability.UNLOCK_LEVEL_STEP) * Ability.UNLOCK_LEVEL_STEP + 1,
                        Collectors.counting()));
    }

    public enum BalanceIssueType {
        ISOLATED_RESEARCH,
        ORPHAN_ITEM,
        TIER_GAP,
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
