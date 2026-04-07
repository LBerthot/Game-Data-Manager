package com.gamedata.domain.dto;

import lombok.Builder;

import java.util.List;
import java.util.Set;

@Builder
public record ItemDTO(
        Long id,
        String code,
        String name,
        String type,
        Integer tier,
        String description,
        Set<Long> materialIds,
        List<String> materialNames,
        Set<Long> resourceTypeIds,
        List<String> resourceTypeNames,
        Long researchId,
        String researchName
) {
    public static ItemDTO empty() {
        return ItemDTO.builder()
                .id(null)
                .code("")
                .name("")
                .type("")
                .tier(1)
                .description("")
                .materialIds(Set.of())
                .materialNames(List.of())
                .resourceTypeIds(Set.of())
                .resourceTypeNames(List.of())
                .researchId(null)
                .researchName("")
                .build();
    }
}
