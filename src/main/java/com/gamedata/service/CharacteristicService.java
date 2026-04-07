package com.gamedata.service;

import com.gamedata.domain.dto.CharacteristicDTO;
import com.gamedata.domain.entity.Characteristic;
import com.gamedata.domain.mapper.EntityMapper;
import com.gamedata.persistence.repository.AbilityRepository;
import com.gamedata.persistence.repository.CharacteristicRepository;
import com.gamedata.persistence.repository.SkillActionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CharacteristicService {

    private final CharacteristicRepository characteristicRepository;
    private final AbilityRepository abilityRepository;
    private final SkillActionRepository skillActionRepository;

    @Transactional
    public CharacteristicDTO create(CharacteristicDTO dto) {
        log.info("Creating characteristic: {} ({})", dto.name(), dto.code());
        validateCharacteristic(dto);
        validateCodeUnique(dto.code(), dto.id());

        var characteristic = Characteristic.builder()
                .code(dto.code().toUpperCase())
                .name(dto.name())
                .description(dto.description())
                .color(dto.color() != null ? dto.color() : "#e74c3c")
                .build();

        return EntityMapper.toDTO(characteristicRepository.save(characteristic));
    }

    @Transactional
    public CharacteristicDTO update(CharacteristicDTO dto) {
        log.info("Updating characteristic: {}", dto.id());
        validateCharacteristic(dto);
        validateCodeUnique(dto.code(), dto.id());

        var characteristic = characteristicRepository.findById(dto.id())
                .orElseThrow(() -> new IllegalArgumentException("Characteristic not found: %d".formatted(dto.id())));

        characteristic.setCode(dto.code().toUpperCase());
        characteristic.setName(dto.name());
        characteristic.setDescription(dto.description());
        characteristic.setColor(dto.color() != null ? dto.color() : "#e74c3c");

        return EntityMapper.toDTO(characteristicRepository.save(characteristic));
    }

    @Transactional
    public void delete(Long id) {
        log.info("Deleting characteristic: {}", id);
        characteristicRepository.deleteById(id);
    }

    public Optional<CharacteristicDTO> findById(Long id) {
        return characteristicRepository.findById(id).map(EntityMapper::toDTO);
    }

    public List<CharacteristicDTO> findAll() {
        return characteristicRepository.findAllByOrderByCodeAsc().stream()
                .map(c -> {
                    var dto = EntityMapper.toDTO(c);
                    return CharacteristicDTO.builder()
                            .id(dto.id())
                            .code(dto.code())
                            .name(dto.name())
                            .description(dto.description())
                            .color(dto.color())
                            .linkedSkillCount(dto.linkedSkillCount())
                            .linkedActionCount((int) skillActionRepository.countActionsByCharacteristicId(c.getId()))
                            .linkedAbilityCount((int) abilityRepository.countByCharacteristicId(c.getId()))
                            .build();
                })
                .toList();
    }

    public List<CharacteristicDTO> search(String searchTerm) {
        return EntityMapper.toCharacteristicDTOList(characteristicRepository.findByNameContainingIgnoreCase(searchTerm));
    }

    public boolean existsByCode(String code) {
        return characteristicRepository.existsByCode(code.toUpperCase());
    }

    public boolean existsByCode(String code, Long excludeId) {
        return characteristicRepository.findByCode(code.toUpperCase())
                .map(c -> !c.getId().equals(excludeId))
                .orElse(false);
    }

    private void validateCharacteristic(CharacteristicDTO dto) {
        if (dto.code() == null || dto.code().isBlank()) {
            throw new IllegalArgumentException("Characteristic code cannot be empty");
        }
        var code = dto.code().trim();
        if (code.length() < 2 || code.length() > 4) {
            throw new IllegalArgumentException("Characteristic code must be 2-4 characters");
        }
        if (!code.matches("[A-Za-z]+")) {
            throw new IllegalArgumentException("Characteristic code must contain only letters");
        }
        if (dto.name() == null || dto.name().isBlank()) {
            throw new IllegalArgumentException("Characteristic name cannot be empty");
        }
    }

    private void validateCodeUnique(String code, Long currentId) {
        characteristicRepository.findByCode(code.toUpperCase()).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new IllegalArgumentException("Characteristic code '%s' already exists".formatted(code));
            }
        });
    }
}
