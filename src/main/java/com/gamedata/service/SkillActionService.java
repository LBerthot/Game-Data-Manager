package com.gamedata.service;

import com.gamedata.domain.dto.ActionCharacteristicDistributionDTO;
import com.gamedata.domain.dto.SkillActionDTO;
import com.gamedata.domain.entity.ActionCharacteristicDistribution;
import com.gamedata.domain.entity.SkillAction;
import com.gamedata.domain.mapper.EntityMapper;
import com.gamedata.persistence.repository.CharacteristicRepository;
import com.gamedata.persistence.repository.SkillActionRepository;
import com.gamedata.persistence.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SkillActionService {

    private final SkillActionRepository skillActionRepository;
    private final SkillRepository skillRepository;
    private final CharacteristicRepository characteristicRepository;
    private final EntityManager entityManager;

    @Transactional
    public SkillActionDTO create(SkillActionDTO dto) {
        log.info("Creating skill action: {} for skill {}", dto.name(), dto.skillId());
        validateAction(dto);

        var skill = skillRepository.findById(dto.skillId())
                .orElseThrow(() -> new IllegalArgumentException("Skill not found: %d".formatted(dto.skillId())));

        var action = SkillAction.builder()
                .code(dto.code())
                .skill(skill)
                .name(dto.name())
                .description(dto.description())
                .baseXp(dto.baseXp() != null ? dto.baseXp() : 10.0)
                .tierModifier(dto.tierModifier() != null ? dto.tierModifier() : 2.0)
                .usageFrequency(dto.usageFrequency() != null ? dto.usageFrequency() : 3)
                .build();

        var saved = skillActionRepository.save(action);
        syncDistributions(saved, dto.distributions());
        return EntityMapper.toDTO(skillActionRepository.save(saved));
    }

    @Transactional
    public SkillActionDTO update(SkillActionDTO dto) {
        log.info("Updating skill action: {}", dto.id());
        validateAction(dto);

        var skill = skillRepository.findById(dto.skillId())
                .orElseThrow(() -> new IllegalArgumentException("Skill not found: %d".formatted(dto.skillId())));

        var action = skillActionRepository.findByIdWithDistributions(dto.id())
                .orElseThrow(() -> new IllegalArgumentException("SkillAction not found: %d".formatted(dto.id())));

        action.setCode(dto.code());
        action.setSkill(skill);
        action.setName(dto.name());
        action.setDescription(dto.description());
        action.setBaseXp(dto.baseXp() != null ? dto.baseXp() : 10.0);
        action.setTierModifier(dto.tierModifier() != null ? dto.tierModifier() : 2.0);
        action.setUsageFrequency(dto.usageFrequency() != null ? dto.usageFrequency() : 3);
        syncDistributions(action, dto.distributions());

        return EntityMapper.toDTO(skillActionRepository.save(action));
    }

    private void syncDistributions(SkillAction action, List<ActionCharacteristicDistributionDTO> distDTOs) {
        if (distDTOs == null) return;

        action.getDistributions().clear();
        entityManager.flush();

        for (var distDTO : distDTOs) {
            if (distDTO.characteristicId() == null) continue;
            var characteristic = characteristicRepository.findById(distDTO.characteristicId())
                    .orElseThrow(() -> new IllegalArgumentException("Characteristic not found: %d".formatted(distDTO.characteristicId())));

            var dist = ActionCharacteristicDistribution.builder()
                    .skillAction(action)
                    .characteristic(characteristic)
                    .percentage(distDTO.percentage() != null ? distDTO.percentage() : 0.0)
                    .build();
            action.getDistributions().add(dist);
        }
    }

    @Transactional
    public void delete(Long id) {
        log.info("Deleting skill action: {}", id);
        skillActionRepository.deleteById(id);
    }

    public Optional<SkillActionDTO> findById(Long id) {
        return skillActionRepository.findByIdWithDistributions(id).map(EntityMapper::toDTO);
    }

    public List<SkillActionDTO> findAll() {
        return EntityMapper.toSkillActionDTOList(skillActionRepository.findAllWithDistributions());
    }

    public List<SkillActionDTO> findBySkillId(Long skillId) {
        return EntityMapper.toSkillActionDTOList(skillActionRepository.findBySkillIdWithDistributions(skillId));
    }

    public boolean existsByCode(String code) {
        return skillActionRepository.existsByCode(code);
    }

    public boolean existsByCode(String code, Long excludeId) {
        return skillActionRepository.findByCode(code)
                .map(a -> !a.getId().equals(excludeId))
                .orElse(false);
    }

    private void validateAction(SkillActionDTO dto) {
        if (dto.code() == null || dto.code().isBlank()) {
            throw new IllegalArgumentException("Action code cannot be empty");
        }
        if (dto.name() == null || dto.name().isBlank()) {
            throw new IllegalArgumentException("Action name cannot be empty");
        }
        if (dto.skillId() == null) {
            throw new IllegalArgumentException("Action must be linked to a skill");
        }
    }
}
