package com.gamedata.domain.dto;

import lombok.Builder;

@Builder
public record ResourceTypeDTO(
        Long id,
        String name,
        String description,
        Double durability,
        Double weight,
        Double inflammability,
        Double decayRate,
        int materialCount
) {
    public static ResourceTypeDTO empty() {
        return ResourceTypeDTO.builder()
                .id(null)
                .name("")
                .description("")
                .durability(0.0)
                .weight(0.0)
                .inflammability(0.0)
                .decayRate(0.0)
                .materialCount(0)
                .build();
    }
}
