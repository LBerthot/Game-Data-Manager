package com.gamedata.ui.components;

import com.gamedata.service.BalancingService.BalanceIssueType;

import java.util.EnumMap;
import java.util.Map;

public final class IssueTypeColors {

    private static final String DEFAULT = "#ffffff";

    private static final Map<BalanceIssueType, String> COLORS = new EnumMap<>(BalanceIssueType.class);

    static {
        COLORS.put(BalanceIssueType.ISOLATED_RESEARCH, "#fdcb6e");
        COLORS.put(BalanceIssueType.RESEARCH_NO_SKILL, "#fdcb6e");
        COLORS.put(BalanceIssueType.ORPHAN_ITEM, "#74b9ff");
        COLORS.put(BalanceIssueType.ITEM_NO_MATERIALS, "#74b9ff");
        COLORS.put(BalanceIssueType.TIER_GAP, "#e74c3c");
        COLORS.put(BalanceIssueType.TIER_PREREQUISITE_VIOLATION, "#e74c3c");
        COLORS.put(BalanceIssueType.HIGH_WEIGHT, "#e67e22");
        COLORS.put(BalanceIssueType.ITEM_TIER_GAP, "#9b59b6");
        COLORS.put(BalanceIssueType.SKILL_NO_CHARACTERISTICS, "#00cec9");
        COLORS.put(BalanceIssueType.SKILL_NO_CATEGORY, "#00cec9");
        COLORS.put(BalanceIssueType.SKILL_NO_ABILITIES, "#00cec9");
        COLORS.put(BalanceIssueType.SKILL_NO_ACTIONS, "#00cec9");
        COLORS.put(BalanceIssueType.SKILL_CHARACTERISTICS_WEIGHT_INVALID, "#00cec9");
        COLORS.put(BalanceIssueType.SKILL_TOO_MANY_CHARACTERISTICS, "#00cec9");
        COLORS.put(BalanceIssueType.SKILL_INCOMPLETE_ABILITIES, "#00cec9");
        COLORS.put(BalanceIssueType.SKILL_ABILITY_LEVEL_GAP, "#00cec9");
        COLORS.put(BalanceIssueType.SKILL_TOO_FEW_ACTIONS, "#00cec9");
        COLORS.put(BalanceIssueType.SKILL_XP_PROGRESSION_FAST, "#00cec9");
        COLORS.put(BalanceIssueType.SKILL_XP_PROGRESSION_SLOW, "#00cec9");
        COLORS.put(BalanceIssueType.UNUSED_CHARACTERISTIC, "#6c5ce7");
        COLORS.put(BalanceIssueType.CHARACTERISTIC_OVERUSED, "#6c5ce7");
        COLORS.put(BalanceIssueType.CHARACTERISTIC_UNDERUSED, "#6c5ce7");
        COLORS.put(BalanceIssueType.CHARACTERISTIC_NO_ABILITIES, "#6c5ce7");
        COLORS.put(BalanceIssueType.CHARACTERISTIC_ABILITY_OVERLOADED, "#6c5ce7");
        COLORS.put(BalanceIssueType.CHARACTERISTIC_ABILITY_UNDERLOADED, "#6c5ce7");
        COLORS.put(BalanceIssueType.CHARACTERISTIC_NO_ACTIONS, "#6c5ce7");
        COLORS.put(BalanceIssueType.CHARACTERISTIC_ACTION_OVERLOADED, "#6c5ce7");
        COLORS.put(BalanceIssueType.CHARACTERISTIC_ACTION_UNDERLOADED, "#6c5ce7");
        COLORS.put(BalanceIssueType.CHARACTERISTIC_TOO_FEW_ACTIONS, "#6c5ce7");
        COLORS.put(BalanceIssueType.CHARACTERISTIC_XP_PROGRESSION_FAST, "#6c5ce7");
        COLORS.put(BalanceIssueType.CHARACTERISTIC_XP_PROGRESSION_SLOW, "#6c5ce7");
        COLORS.put(BalanceIssueType.ACTION_NO_DISTRIBUTION, "#fd79a8");
        COLORS.put(BalanceIssueType.ACTION_DISTRIBUTION_INVALID, "#fd79a8");
        COLORS.put(BalanceIssueType.ACTION_NO_XP, "#fd79a8");
        COLORS.put(BalanceIssueType.ACTION_DISTRIBUTION_UNLINKED_CHAR, "#fd79a8");
        COLORS.put(BalanceIssueType.SKILL_XP_IMBALANCE, "#fd79a8");
        COLORS.put(BalanceIssueType.ACTION_XP_TOO_HIGH_FOR_FREQUENCY, "#fd79a8");
        COLORS.put(BalanceIssueType.ACTION_XP_RATE_TOO_HIGH, "#fd79a8");
        COLORS.put(BalanceIssueType.ACTION_XP_RATE_TOO_LOW, "#fd79a8");
        COLORS.put(BalanceIssueType.CATEGORY_EMPTY, "#ffeaa7");
        COLORS.put(BalanceIssueType.CATEGORY_IMBALANCED, "#ffeaa7");
    }

    private IssueTypeColors() {
    }

    public static String of(BalanceIssueType type) {
        return COLORS.getOrDefault(type, DEFAULT);
    }
}
