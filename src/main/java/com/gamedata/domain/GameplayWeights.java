package com.gamedata.domain;

/**
 * Shared gameplay weight formula for researches. Used by balancing checks and display
 * so the value is computed consistently everywhere.
 */
public final class GameplayWeights {

    public static final double ITEM_UNLOCK_WEIGHT = 3.0;
    public static final double CHILD_RESEARCH_WEIGHT = 5.0;

    private GameplayWeights() {
    }

    public static double of(int unlockedItemCount, long childResearchCount) {
        return unlockedItemCount * ITEM_UNLOCK_WEIGHT + childResearchCount * CHILD_RESEARCH_WEIGHT;
    }
}
