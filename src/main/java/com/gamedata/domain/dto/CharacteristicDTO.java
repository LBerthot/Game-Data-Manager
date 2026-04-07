package com.gamedata.domain.dto;

import lombok.Builder;

@Builder
public record CharacteristicDTO(
        Long id,
        String code,
        String name,
        String description,
        String color,
        int linkedSkillCount,
        int linkedActionCount,
        int linkedAbilityCount
) {
    public static CharacteristicDTO empty() {
        return CharacteristicDTO.builder()
                .id(null)
                .code("")
                .name("")
                .description("")
                .color("#e74c3c")
                .linkedSkillCount(0)
                .linkedActionCount(0)
                .linkedAbilityCount(0)
                .build();
    }
}
