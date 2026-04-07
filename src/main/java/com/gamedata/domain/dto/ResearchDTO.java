package com.gamedata.domain.dto;

import lombok.Builder;

import java.util.List;
import java.util.Set;

@Builder
public record ResearchDTO(
        Long id,
        String code,
        String name,
        Integer tier,
        String description,
        Long skillId,
        String skillName,
        Set<Long> prerequisiteIds,
        List<String> prerequisiteNames,
        int unlockedItemCount,
        List<String> unlockedItemNames,
        Double gameplayWeight
) {
    public static ResearchDTO empty() {
        return ResearchDTO.builder()
                .id(null)
                .code("")
                .name("")
                .tier(1)
                .description("")
                .skillId(null)
                .skillName("")
                .prerequisiteIds(Set.of())
                .prerequisiteNames(List.of())
                .unlockedItemCount(0)
                .unlockedItemNames(List.of())
                .gameplayWeight(0.0)
                .build();
    }
}
