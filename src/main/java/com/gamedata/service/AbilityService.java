package com.gamedata.service;

import com.gamedata.domain.dto.AbilityDTO;
import com.gamedata.domain.entity.Ability;
import com.gamedata.domain.mapper.EntityMapper;
import com.gamedata.persistence.repository.AbilityRepository;
import com.gamedata.persistence.repository.CharacteristicRepository;
import com.gamedata.persistence.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AbilityService {

    private final AbilityRepository abilityRepository;
    private final SkillRepository skillRepository;
    private final CharacteristicRepository characteristicRepository;

    @Transactional
    public AbilityDTO create(AbilityDTO dto) {
        log.info("Creating ability: {} for skill {} / characteristic {}", dto.name(), dto.skillId(), dto.characteristicId());
        validateAbility(dto);

        if (dto.skillId() != null) {
            long count = abilityRepository.countBySkillId(dto.skillId());
            if (count >= 10) {
                throw new IllegalArgumentException("Skill cannot have more than 10 abilities");
            }
        }

        var builder = Ability.builder()
                .code(dto.code())
                .name(dto.name())
                .description(dto.description())
                .unlockLevel(dto.unlockLevel())
                .effectDescription(dto.effectDescription());

        if (dto.skillId() != null) {
            builder.skill(skillRepository.findById(dto.skillId())
                    .orElseThrow(() -> new IllegalArgumentException("Skill not found: %d".formatted(dto.skillId()))));
        }
        if (dto.characteristicId() != null) {
            builder.characteristic(characteristicRepository.findById(dto.characteristicId())
                    .orElseThrow(() -> new IllegalArgumentException("Characteristic not found: %d".formatted(dto.characteristicId()))));
        }

        return EntityMapper.toDTO(abilityRepository.save(builder.build()));
    }

    @Transactional
    public AbilityDTO update(AbilityDTO dto) {
        log.info("Updating ability: {}", dto.id());
        validateAbility(dto);

        var ability = abilityRepository.findById(dto.id())
                .orElseThrow(() -> new IllegalArgumentException("Ability not found: %d".formatted(dto.id())));

        // Check ability limit for skill, but exclude the current ability
        if (dto.skillId() != null) {
            long count = abilityRepository.countBySkillId(dto.skillId());
            // If ability is being moved to a different skill or skill is unchanged,
            // we need to check if the new skill already has 10 abilities
            var currentSkillId = ability.getSkill() != null ? ability.getSkill().getId() : null;
            if (!dto.skillId().equals(currentSkillId) && count >= 10) {
                throw new IllegalArgumentException("Skill cannot have more than 10 abilities");
            }
        }

        ability.setCode(dto.code());
        ability.setName(dto.name());
        ability.setDescription(dto.description());
        ability.setUnlockLevel(dto.unlockLevel());
        ability.setEffectDescription(dto.effectDescription());

        if (dto.skillId() != null) {
            ability.setSkill(skillRepository.findById(dto.skillId())
                    .orElseThrow(() -> new IllegalArgumentException("Skill not found: %d".formatted(dto.skillId()))));
        } else {
            ability.setSkill(null);
        }
        if (dto.characteristicId() != null) {
            ability.setCharacteristic(characteristicRepository.findById(dto.characteristicId())
                    .orElseThrow(() -> new IllegalArgumentException("Characteristic not found: %d".formatted(dto.characteristicId()))));
        } else {
            ability.setCharacteristic(null);
        }

        return EntityMapper.toDTO(abilityRepository.save(ability));
    }

    @Transactional
    public void delete(Long id) {
        log.info("Deleting ability: {}", id);
        abilityRepository.deleteById(id);
    }

    public Optional<AbilityDTO> findById(Long id) {
        return abilityRepository.findById(id).map(EntityMapper::toDTO);
    }

    public List<AbilityDTO> findAll() {
        return EntityMapper.toAbilityDTOList(abilityRepository.findAllWithSkill());
    }

    public List<AbilityDTO> findBySkillId(Long skillId) {
        return EntityMapper.toAbilityDTOList(abilityRepository.findBySkillIdWithSkill(skillId));
    }

    public boolean existsByCode(String code) {
        return abilityRepository.existsByCode(code);
    }

    public boolean existsByCode(String code, Long excludeId) {
        return abilityRepository.findByCode(code)
                .map(a -> !a.getId().equals(excludeId))
                .orElse(false);
    }

    private void validateAbility(AbilityDTO dto) {
        if (dto.code() == null || dto.code().isBlank()) {
            throw new IllegalArgumentException("Ability code cannot be empty");
        }
        if (dto.name() == null || dto.name().isBlank()) {
            throw new IllegalArgumentException("Ability name cannot be empty");
        }
        if (dto.skillId() == null && dto.characteristicId() == null) {
            throw new IllegalArgumentException("Ability must be linked to a skill or a characteristic");
        }
        if (dto.unlockLevel() == null || dto.unlockLevel() < 10 || dto.unlockLevel() > 100) {
            throw new IllegalArgumentException("Ability unlock level must be between 10 and 100");
        }
        if (dto.unlockLevel() % 10 != 0) {
            throw new IllegalArgumentException("Ability unlock level must be a multiple of 10");
        }
    }
}
