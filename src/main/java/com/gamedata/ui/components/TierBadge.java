package com.gamedata.ui.components;

import javafx.scene.control.Label;

public class TierBadge extends Label {

    public static final String TIER = "tier-";

    public TierBadge(int tier) {
        super("T".concat(String.valueOf(tier)));
        getStyleClass().addAll("tier-badge", TIER.concat(String.valueOf(tier)));
    }

    public void setTier(int tier) {
        setText("T".concat(String.valueOf(tier)));
        getStyleClass().removeIf(s -> s.startsWith(TIER));
        getStyleClass().addAll("tier-badge", TIER + tier);
    }
}
