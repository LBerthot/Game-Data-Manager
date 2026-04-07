package com.gamedata.domain.dto;

import lombok.Builder;

@Builder
public record MaterialDTO(
        Long id,
        String code,
        String name,
        Integer tier,
        Long resourceTypeId,
        String resourceTypeName
) {
    public static MaterialDTO empty() {
        return MaterialDTO.builder()
                .id(null)
                .code("")
                .name("")
                .tier(1)
                .resourceTypeId(null)
                .resourceTypeName("")
                .build();
    }
}
