package com.gamedata.domain.dto;

import lombok.Builder;

@Builder
public record SkillCharacteristicLinkDTO(
        Long id,
        Long characteristicId,
        String characteristicCode,
        String characteristicName,
        Double weight
) {
}
