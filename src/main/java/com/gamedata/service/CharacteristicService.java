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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CharacteristicService {

    private static final String DEFAULT_COLOR = "#e74c3c";

    private final CharacteristicRepository characteristicRepository;
    private final AbilityRepository abilityRepository;
    private final SkillActionRepository skillActionRepository;
    private final VersionContextService versionContext;

    @Transactional
    public CharacteristicDTO create(CharacteristicDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Creating characteristic: {} ({})", dto.name(), dto.code());
        validateCharacteristic(dto);
        validateCodeUnique(dto.code(), dto.id());

        var characteristic = Characteristic.builder()
                .code(dto.code().toUpperCase())
                .name(dto.name())
                .description(dto.description())
                .color(dto.color() != null ? dto.color() : DEFAULT_COLOR)
                .build();

        versionContext.stampNew(characteristic);
        return EntityMapper.toDTO(characteristicRepository.save(characteristic));
    }

    @Transactional
    public CharacteristicDTO update(CharacteristicDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Updating characteristic: {}", dto.id());
        validateCharacteristic(dto);
        validateCodeUnique(dto.code(), dto.id());

        var characteristic = characteristicRepository.findById(dto.id())
                .orElseThrow(() -> new IllegalArgumentException("Characteristic not found: %d".formatted(dto.id())));

        characteristic.setCode(dto.code().toUpperCase());
        characteristic.setName(dto.name());
        characteristic.setDescription(dto.description());
        characteristic.setColor(dto.color() != null ? dto.color() : DEFAULT_COLOR);
        characteristic.markModifiedSinceParent();

        return EntityMapper.toDTO(characteristicRepository.save(characteristic));
    }

    @Transactional
    public void delete(Long id) {
        versionContext.assertActiveVersionEditable();
        log.info("Deleting characteristic: {}", id);
        characteristicRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Optional<CharacteristicDTO> findById(Long id) {
        return characteristicRepository.findByIdWithLinkedSkills(id).map(EntityMapper::toDTO);
    }

    @Transactional(readOnly = true)
    public List<CharacteristicDTO> findAll() {
        return mapWithUsageCounts(characteristicRepository.findAllWithLinkedSkills(versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public List<CharacteristicDTO> search(String searchTerm) {
        return mapWithUsageCounts(characteristicRepository.findByVersionIdAndNameContainingIgnoreCase(versionContext.getActiveVersionId(), searchTerm));
    }

    /** Two grouped queries fill linked action/ability counts — no per-row COUNT. */
    private List<CharacteristicDTO> mapWithUsageCounts(List<Characteristic> characteristics) {
        var versionId = versionContext.getActiveVersionId();
        var actionCounts = toCountMap(skillActionRepository.countActionsPerCharacteristic(versionId));
        var abilityCounts = toCountMap(abilityRepository.countPerCharacteristic(versionId));
        return characteristics.stream()
                .map(c -> EntityMapper.toDTO(c, actionCounts.getOrDefault(c.getId(), 0), abilityCounts.getOrDefault(c.getId(), 0)))
                .toList();
    }

    private static Map<Long, Integer> toCountMap(List<Object[]> rows) {
        Map<Long, Integer> counts = new HashMap<>();
        for (var row : rows) {
            counts.put((Long) row[0], ((Number) row[1]).intValue());
        }
        return counts;
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code) {
        return characteristicRepository.existsByCodeAndVersionId(code.toUpperCase(), versionContext.getActiveVersionId());
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code, Long excludeId) {
        return characteristicRepository.findByCodeAndVersionId(code.toUpperCase(), versionContext.getActiveVersionId())
                .map(c -> !c.getId().equals(excludeId))
                .orElse(false);
    }

    private void validateCharacteristic(CharacteristicDTO dto) {
        if (dto.code() == null || dto.code().isBlank()) {
            throw new IllegalArgumentException("Characteristic code cannot be empty");
        }
        var code = dto.code().trim();
        if (code.length() < Characteristic.CODE_MIN_LENGTH || code.length() > Characteristic.CODE_MAX_LENGTH) {
            throw new IllegalArgumentException("Characteristic code must be %d-%d characters"
                    .formatted(Characteristic.CODE_MIN_LENGTH, Characteristic.CODE_MAX_LENGTH));
        }
        if (!code.matches(Characteristic.CODE_PATTERN)) {
            throw new IllegalArgumentException("Characteristic code must contain only letters");
        }
        if (dto.name() == null || dto.name().isBlank()) {
            throw new IllegalArgumentException("Characteristic name cannot be empty");
        }
    }

    private void validateCodeUnique(String code, Long currentId) {
        characteristicRepository.findByCodeAndVersionId(code.toUpperCase(), versionContext.getActiveVersionId()).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new IllegalArgumentException("Characteristic code '%s' already exists".formatted(code));
            }
        });
    }
}
