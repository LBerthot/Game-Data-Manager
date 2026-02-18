package com.gamedata.service;

import com.gamedata.domain.dto.ResearchDTO;
import com.gamedata.domain.dto.ItemDTO;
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
    private final ResearchService researchService;
    private final ItemService itemService;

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
        for (int tier = 1; tier <= 4; tier++) {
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

    public BalanceStatistics getStatistics() {
        var researches = researchService.findAll();
        var items = itemService.findAll();

        var avgWeight = researches.stream().mapToDouble(this::calculateGameplayWeight).average().orElse(0.0);
        var avgItems = researches.stream().mapToInt(ResearchDTO::unlockedItemCount).average().orElse(0.0);
        var avgPrereqs = researches.stream().mapToInt(r -> r.prerequisiteIds().size()).average().orElse(0.0);

        return new BalanceStatistics(
                researches.size(), items.size(),
                avgWeight, avgItems, avgPrereqs,
                findIsolatedResearches().size(),
                findOrphanItems().size()
        );
    }

    public record BalanceIssue(
            BalanceIssueType type,
            String message,
            Long entityId,
            String entityType
    ) {}

    public enum BalanceIssueType {
        ISOLATED_RESEARCH,
        ORPHAN_ITEM,
        TIER_GAP,
        OVERPOWERED,
        PROGRESSION_BREAK,
        TIER_PREREQUISITE_VIOLATION,
        ITEM_TIER_GAP,
        HIGH_WEIGHT
    }

    public record BalanceStatistics(
            int totalResearches,
            int totalItems,
            double averageGameplayWeight,
            double averageItemsPerResearch,
            double averagePrerequisites,
            int isolatedResearches,
            int orphanItems
    ) {}
}
