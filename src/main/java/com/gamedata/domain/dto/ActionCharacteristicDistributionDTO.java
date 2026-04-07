package com.gamedata.domain.dto;

import lombok.Builder;

@Builder
public record ActionCharacteristicDistributionDTO(
        Long id,
        Long characteristicId,
        String characteristicCode,
        Double percentage
) {
}
