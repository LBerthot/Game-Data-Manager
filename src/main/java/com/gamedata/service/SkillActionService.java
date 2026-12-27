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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SkillActionService {

    private final SkillActionRepository skillActionRepository;
    private final SkillRepository skillRepository;
    private final CharacteristicRepository characteristicRepository;
    private final VersionContextService versionContext;

    @Transactional
    public SkillActionDTO create(SkillActionDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Creating skill action: {} for skill {}", dto.name(), dto.skillId());
        validateAction(dto);
        validateCodeUnique(dto.code(), null);

        var skill = skillRepository.findById(dto.skillId())
                .orElseThrow(() -> new IllegalArgumentException("Skill not found: %d".formatted(dto.skillId())));

        var action = SkillAction.builder()
                .code(dto.code())
                .skill(skill)
                .name(dto.name())
                .description(dto.description())
                .baseXp(Objects.requireNonNullElse(dto.baseXp(), SkillAction.DEFAULT_BASE_XP))
                .tierModifier(Objects.requireNonNullElse(dto.tierModifier(), SkillAction.DEFAULT_TIER_MODIFIER))
                .usageFrequency(Objects.requireNonNullElse(dto.usageFrequency(), SkillAction.DEFAULT_USAGE_FREQUENCY))
                .build();

        versionContext.stampNew(action);
        syncDistributions(action, dto.distributions());
        return EntityMapper.toDTO(skillActionRepository.save(action));
    }

    @Transactional
    public SkillActionDTO update(SkillActionDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Updating skill action: {}", dto.id());
        validateAction(dto);
        validateCodeUnique(dto.code(), dto.id());

        var skill = skillRepository.findById(dto.skillId()).orElseThrow(() -> new IllegalArgumentException("Skill not found: %d".formatted(dto.skillId())));

        var action = skillActionRepository.findByIdWithDistributions(dto.id()).orElseThrow(() -> new IllegalArgumentException("SkillAction not found: %d".formatted(dto.id())));

        action.setCode(dto.code());
        action.setSkill(skill);
        action.setName(dto.name());
        action.setDescription(dto.description());
        action.setBaseXp(Objects.requireNonNullElse(dto.baseXp(), SkillAction.DEFAULT_BASE_XP));
        action.setTierModifier(Objects.requireNonNullElse(dto.tierModifier(), SkillAction.DEFAULT_TIER_MODIFIER));
        action.setUsageFrequency(Objects.requireNonNullElse(dto.usageFrequency(), SkillAction.DEFAULT_USAGE_FREQUENCY));
        action.markModifiedSinceParent();
        syncDistributions(action, dto.distributions());

        return EntityMapper.toDTO(skillActionRepository.save(action));
    }

    /**
     * Reconciles persisted distributions with the desired list: kept rows are updated
     * in place and removed rows are orphaned, avoiding the transient
     * (skill_action_id, characteristic_id) unique violation of a clear-and-rebuild.
     */
    private void syncDistributions(SkillAction action, List<ActionCharacteristicDistributionDTO> distDTOs) {
        if (distDTOs == null) return;

        Map<Long, ActionCharacteristicDistributionDTO> desired = new LinkedHashMap<>();
        for (var distDTO : distDTOs) {
            if (distDTO.characteristicId() != null) {
                desired.put(distDTO.characteristicId(), distDTO);
            }
        }

        var distributions = action.getDistributions();
        distributions.removeIf(d -> !desired.containsKey(d.getCharacteristic().getId()));
        distributions.forEach(d -> d.setPercentage(
                Objects.requireNonNullElse(desired.get(d.getCharacteristic().getId()).percentage(), 0.0)));

        for (var distDTO : desired.values()) {
            var characteristicId = distDTO.characteristicId();
            var alreadyDistributed = distributions.stream().anyMatch(d -> d.getCharacteristic().getId().equals(characteristicId));
            if (alreadyDistributed) continue;

            var characteristic = characteristicRepository.findById(characteristicId)
                    .orElseThrow(() -> new IllegalArgumentException("Characteristic not found: %d".formatted(characteristicId)));
            var distribution = ActionCharacteristicDistribution.builder()
                    .skillAction(action)
                    .characteristic(characteristic)
                    .percentage(Objects.requireNonNullElse(distDTO.percentage(), 0.0))
                    .build();
            distribution.setVersion(action.getVersion());
            distributions.add(distribution);
        }
    }

    @Transactional
    public void delete(Long id) {
        versionContext.assertActiveVersionEditable();
        log.info("Deleting skill action: {}", id);
        skillActionRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Optional<SkillActionDTO> findById(Long id) {
        return skillActionRepository.findByIdWithDistributions(id).map(EntityMapper::toDTO);
    }

    @Transactional(readOnly = true)
    public List<SkillActionDTO> findAll() {
        return EntityMapper.toSkillActionDTOList(skillActionRepository.findAllWithDistributions(versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public List<SkillActionDTO> findBySkillId(Long skillId) {
        return EntityMapper.toSkillActionDTOList(skillActionRepository.findBySkillIdWithDistributions(skillId, versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code) {
        return skillActionRepository.existsByCodeAndVersionId(code, versionContext.getActiveVersionId());
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code, Long excludeId) {
        return skillActionRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId())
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

    private void validateCodeUnique(String code, Long currentId) {
        skillActionRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId()).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new IllegalArgumentException("Action code '%s' already exists".formatted(code));
            }
        });
    }
}
