package com.gamedata.domain.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum SkillCategory {
    SURVIVAL("Survival"),
    INFRASTRUCTURE("Infrastructure"),
    CRAFTING("Crafting"),
    COMBAT("Combat"),
    RESEARCH("Research"),
    SOCIAL("Social");

    private final String displayName;

    @Override
    public String toString() {
        return displayName;
    }
}
