package com.gamedata.domain.dto;

import lombok.Builder;

import java.util.List;

@Builder
public record SkillActionDTO(
        Long id,
        String code,
        Long skillId,
        String skillName,
        String name,
        String description,
        Double baseXp,
        Double tierModifier,
        Integer usageFrequency,
        List<ActionCharacteristicDistributionDTO> distributions
) {
    public static SkillActionDTO empty(Long skillId) {
        return SkillActionDTO.builder()
                .id(null)
                .code("")
                .skillId(skillId)
                .skillName("")
                .name("")
                .description("")
                .baseXp(10.0)
                .tierModifier(0.10)
                .usageFrequency(3)
                .distributions(List.of())
                .build();
    }
}
