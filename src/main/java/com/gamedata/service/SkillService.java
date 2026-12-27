package com.gamedata.service;

import com.gamedata.domain.dto.SkillCharacteristicLinkDTO;
import com.gamedata.domain.dto.SkillDTO;
import com.gamedata.domain.entity.Skill;
import com.gamedata.domain.entity.SkillCategory;
import com.gamedata.domain.entity.SkillCharacteristicLink;
import com.gamedata.domain.mapper.EntityMapper;
import com.gamedata.persistence.repository.CharacteristicRepository;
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
public class SkillService {

    private static final String DEFAULT_COLOR = "#3498db";

    private final SkillRepository skillRepository;
    private final CharacteristicRepository characteristicRepository;
    private final VersionContextService versionContext;

    @Transactional
    public SkillDTO create(SkillDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Creating skill: {}", dto.name());
        validateSkill(dto);
        validateCodeUnique(dto.code(), null);

        var skill = Skill.builder()
                .code(dto.code())
                .name(dto.name())
                .description(dto.description())
                .color(dto.color() != null ? dto.color() : DEFAULT_COLOR)
                .category(resolveCategory(dto.category()))
                .build();

        versionContext.stampNew(skill);
        syncCharacteristicLinks(skill, dto.characteristicLinks());
        return EntityMapper.toDTO(skillRepository.save(skill));
    }

    @Transactional
    public SkillDTO update(SkillDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Updating skill: {}", dto.id());
        validateSkill(dto);
        validateCodeUnique(dto.code(), dto.id());

        var skill = skillRepository.findByIdWithRelations(dto.id())
                .orElseThrow(() -> new IllegalArgumentException("Skill not found: %d".formatted(dto.id())));

        skill.setCode(dto.code());
        skill.setName(dto.name());
        skill.setDescription(dto.description());
        skill.setColor(dto.color() != null ? dto.color() : DEFAULT_COLOR);
        skill.setCategory(resolveCategory(dto.category()));
        skill.markModifiedSinceParent();
        syncCharacteristicLinks(skill, dto.characteristicLinks());

        return EntityMapper.toDTO(skillRepository.save(skill));
    }

    /**
     * Reconciles the persisted links with the desired list: kept links are updated in
     * place and removed links are orphaned. This avoids the transient
     * (skill_id, characteristic_id) unique violation that a clear-and-rebuild causes.
     */
    private void syncCharacteristicLinks(Skill skill, List<SkillCharacteristicLinkDTO> linkDTOs) {
        if (linkDTOs == null) return;

        Map<Long, SkillCharacteristicLinkDTO> desired = new LinkedHashMap<>();
        for (var linkDTO : linkDTOs) {
            if (linkDTO.characteristicId() != null) {
                desired.put(linkDTO.characteristicId(), linkDTO);
            }
        }

        var links = skill.getCharacteristicLinks();
        links.removeIf(link -> !desired.containsKey(link.getCharacteristic().getId()));
        links.forEach(link -> link.setWeight(Objects.requireNonNullElse(desired.get(link.getCharacteristic().getId()).weight(), 0.0)));

        for (var linkDTO : desired.values()) {
            var characteristicId = linkDTO.characteristicId();
            var alreadyLinked = links.stream().anyMatch(link -> link.getCharacteristic().getId().equals(characteristicId));
            if (alreadyLinked) continue;

            var characteristic = characteristicRepository.findById(characteristicId)
                    .orElseThrow(() -> new IllegalArgumentException("Characteristic not found: %d".formatted(characteristicId)));
            var link = SkillCharacteristicLink.builder()
                    .skill(skill)
                    .characteristic(characteristic)
                    .weight(Objects.requireNonNullElse(linkDTO.weight(), 0.0))
                    .build();
            link.setVersion(skill.getVersion());
            links.add(link);
        }
    }

    @Transactional
    public void delete(Long id) {
        versionContext.assertActiveVersionEditable();
        log.info("Deleting skill: {}", id);
        skillRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Optional<SkillDTO> findById(Long id) {
        return skillRepository.findByIdWithRelations(id).map(EntityMapper::toDTO);
    }

    @Transactional(readOnly = true)
    public List<SkillDTO> findAll() {
        return EntityMapper.toSkillDTOList(skillRepository.findAllWithRelations(versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public List<SkillDTO> search(String searchTerm) {
        return EntityMapper.toSkillDTOList(skillRepository.findByVersionIdAndNameContainingIgnoreCase(versionContext.getActiveVersionId(), searchTerm));
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code) {
        return skillRepository.existsByCodeAndVersionId(code, versionContext.getActiveVersionId());
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code, Long excludeId) {
        return skillRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId())
                .map(s -> !s.getId().equals(excludeId))
                .orElse(false);
    }

    private SkillCategory resolveCategory(String category) {
        if (category == null || category.isBlank()) return null;
        try {
            return SkillCategory.valueOf(category);
        } catch (IllegalArgumentException _) {
            return null;
        }
    }

    private void validateSkill(SkillDTO dto) {
        if (dto.code() == null || dto.code().isBlank()) {
            throw new IllegalArgumentException("Skill code cannot be empty");
        }
        if (dto.name() == null || dto.name().isBlank()) {
            throw new IllegalArgumentException("Skill name cannot be empty");
        }
    }

    private void validateCodeUnique(String code, Long currentId) {
        skillRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId()).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new IllegalArgumentException("Skill code '%s' already exists".formatted(code));
            }
        });
    }
}
