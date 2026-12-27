package com.gamedata.service;

import com.gamedata.domain.dto.AbilityDTO;
import com.gamedata.domain.entity.Ability;
import com.gamedata.domain.entity.Characteristic;
import com.gamedata.domain.entity.Skill;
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
    private final VersionContextService versionContext;

    @Transactional
    public AbilityDTO create(AbilityDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Creating ability: {} for skill {} / characteristic {}", dto.name(), dto.skillId(), dto.characteristicId());
        validateAbility(dto);
        validateCodeUnique(dto.code(), null);

        if (dto.skillId() != null && abilityRepository.countBySkillIdAndVersionId(dto.skillId(), versionContext.getActiveVersionId()) >= Ability.MAX_PER_SKILL) {
            throw new IllegalArgumentException("Skill cannot have more than %d abilities".formatted(Ability.MAX_PER_SKILL));
        }

        var ability = Ability.builder()
                .code(dto.code())
                .name(dto.name())
                .description(dto.description())
                .unlockLevel(dto.unlockLevel())
                .effectDescription(dto.effectDescription())
                .skill(resolveSkill(dto.skillId()))
                .characteristic(resolveCharacteristic(dto.characteristicId()))
                .build();

        versionContext.stampNew(ability);
        return EntityMapper.toDTO(abilityRepository.save(ability));
    }

    @Transactional
    public AbilityDTO update(AbilityDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Updating ability: {}", dto.id());
        validateAbility(dto);
        validateCodeUnique(dto.code(), dto.id());

        var ability = abilityRepository.findById(dto.id()).orElseThrow(() -> new IllegalArgumentException("Ability not found: %d".formatted(dto.id())));

        var currentSkillId = ability.getSkill() != null ? ability.getSkill().getId() : null;
        if (dto.skillId() != null && !dto.skillId().equals(currentSkillId) && abilityRepository.countBySkillIdAndVersionId(dto.skillId(), versionContext.getActiveVersionId()) >= Ability.MAX_PER_SKILL) {
            throw new IllegalArgumentException("Skill cannot have more than %d abilities".formatted(Ability.MAX_PER_SKILL));
        }

        ability.setCode(dto.code());
        ability.setName(dto.name());
        ability.setDescription(dto.description());
        ability.setUnlockLevel(dto.unlockLevel());
        ability.setEffectDescription(dto.effectDescription());
        ability.setSkill(resolveSkill(dto.skillId()));
        ability.setCharacteristic(resolveCharacteristic(dto.characteristicId()));
        ability.markModifiedSinceParent();

        return EntityMapper.toDTO(abilityRepository.save(ability));
    }

    @Transactional
    public void delete(Long id) {
        versionContext.assertActiveVersionEditable();
        log.info("Deleting ability: {}", id);
        abilityRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Optional<AbilityDTO> findById(Long id) {
        return abilityRepository.findByIdWithRelations(id).map(EntityMapper::toDTO);
    }

    @Transactional(readOnly = true)
    public List<AbilityDTO> findAll() {
        return EntityMapper.toAbilityDTOList(abilityRepository.findAllWithSkill(versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public List<AbilityDTO> findBySkillId(Long skillId) {
        return EntityMapper.toAbilityDTOList(abilityRepository.findBySkillIdWithSkill(skillId, versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code) {
        return abilityRepository.existsByCodeAndVersionId(code, versionContext.getActiveVersionId());
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code, Long excludeId) {
        return abilityRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId()).map(a -> !a.getId().equals(excludeId)).orElse(false);
    }

    private Skill resolveSkill(Long skillId) {
        if (skillId == null) return null;
        return skillRepository.findById(skillId).orElseThrow(() -> new IllegalArgumentException("Skill not found: %d".formatted(skillId)));
    }

    private Characteristic resolveCharacteristic(Long characteristicId) {
        if (characteristicId == null) return null;
        return characteristicRepository.findById(characteristicId)
                .orElseThrow(() -> new IllegalArgumentException("Characteristic not found: %d".formatted(characteristicId)));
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
        if (dto.unlockLevel() == null || dto.unlockLevel() < Ability.MIN_UNLOCK_LEVEL || dto.unlockLevel() > Ability.MAX_UNLOCK_LEVEL) {
            throw new IllegalArgumentException("Ability unlock level must be between %d and %d".formatted(Ability.MIN_UNLOCK_LEVEL, Ability.MAX_UNLOCK_LEVEL));
        }
        if (dto.unlockLevel() % Ability.UNLOCK_LEVEL_STEP != 0) {
            throw new IllegalArgumentException("Ability unlock level must be a multiple of %d".formatted(Ability.UNLOCK_LEVEL_STEP));
        }
    }

    private void validateCodeUnique(String code, Long currentId) {
        abilityRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId()).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new IllegalArgumentException("Ability code '%s' already exists".formatted(code));
            }
        });
    }
}
