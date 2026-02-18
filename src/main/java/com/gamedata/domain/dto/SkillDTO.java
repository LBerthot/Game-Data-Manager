package com.gamedata.domain.dto;

import lombok.Builder;

@Builder
public record SkillDTO(
        Long id,
        String name,
        String description,
        String color
) {
    public static SkillDTO empty() {
        return SkillDTO.builder()
                .id(null)
                .name("")
                .description("")
                .color("#3498db")
                .build();
    }
}
