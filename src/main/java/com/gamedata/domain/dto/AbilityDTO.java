package com.gamedata.domain.dto;

import lombok.Builder;

@Builder
public record AbilityDTO(
        Long id,
        String code,
        Long skillId,
        String skillName,
        Long characteristicId,
        String characteristicName,
        String name,
        String description,
        Integer unlockLevel,
        String effectDescription
) {
    public static AbilityDTO empty() {
        return AbilityDTO.builder()
                .id(null)
                .code("")
                .skillId(null)
                .skillName("")
                .characteristicId(null)
                .characteristicName("")
                .name("")
                .description("")
                .unlockLevel(1)
                .effectDescription("")
                .build();
    }
}
