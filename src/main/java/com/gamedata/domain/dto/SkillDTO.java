package com.gamedata.domain.dto;

import lombok.Builder;

import java.util.List;

@Builder
public record SkillDTO(
        Long id,
        String code,
        String name,
        String description,
        String color,
        String category,
        List<SkillCharacteristicLinkDTO> characteristicLinks,
        int abilityCount,
        int actionCount
) {
    public static SkillDTO empty() {
        return SkillDTO.builder()
                .id(null)
                .code("")
                .name("")
                .description("")
                .color("#3498db")
                .category(null)
                .characteristicLinks(List.of())
                .abilityCount(0)
                .actionCount(0)
                .build();
    }
}
