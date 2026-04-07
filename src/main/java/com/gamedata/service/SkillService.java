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

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SkillService {

    private final SkillRepository skillRepository;
    private final CharacteristicRepository characteristicRepository;
    private final jakarta.persistence.EntityManager entityManager;

    @Transactional
    public SkillDTO create(SkillDTO dto) {
        log.info("Creating skill: {}", dto.name());
        validateSkill(dto);

        var skill = Skill.builder()
                .code(dto.code())
                .name(dto.name())
                .description(dto.description())
                .color(dto.color() != null ? dto.color() : "#3498db")
                .category(resolveCategory(dto.category()))
                .build();

        var saved = skillRepository.save(skill);
        syncCharacteristicLinks(saved, dto.characteristicLinks());
        return EntityMapper.toDTO(skillRepository.save(saved));
    }

    @Transactional
    public SkillDTO update(SkillDTO dto) {
        log.info("Updating skill: {}", dto.id());
        validateSkill(dto);

        var skill = skillRepository.findById(dto.id()).orElseThrow(() -> new IllegalArgumentException("Skill not found: ".concat(dto.id().toString())));

        skill.setCode(dto.code());
        skill.setName(dto.name());
        skill.setDescription(dto.description());
        skill.setColor(dto.color() != null ? dto.color() : "#3498db");
        skill.setCategory(resolveCategory(dto.category()));
        syncCharacteristicLinks(skill, dto.characteristicLinks());

        return EntityMapper.toDTO(skillRepository.save(skill));
    }

    private void syncCharacteristicLinks(Skill skill, List<SkillCharacteristicLinkDTO> linkDTOs) {
        if (linkDTOs == null) return;

        skill.getCharacteristicLinks().clear();
        entityManager.flush();

        for (var linkDTO : linkDTOs) {
            if (linkDTO.characteristicId() == null) continue;
            var characteristic = characteristicRepository.findById(linkDTO.characteristicId())
                    .orElseThrow(() -> new IllegalArgumentException("Characteristic not found: %d".formatted(linkDTO.characteristicId())));

            var link = SkillCharacteristicLink.builder()
                    .skill(skill)
                    .characteristic(characteristic)
                    .weight(linkDTO.weight() != null ? linkDTO.weight() : 0.0)
                    .build();
            skill.getCharacteristicLinks().add(link);
        }
    }

    @Transactional
    public void delete(Long id) {
        log.info("Deleting skill: {}", id);
        skillRepository.deleteById(id);
    }

    public Optional<SkillDTO> findById(Long id) {
        return skillRepository.findById(id).map(EntityMapper::toDTO);
    }

    public List<SkillDTO> findAll() {
        return EntityMapper.toSkillDTOList(skillRepository.findAllWithRelations());
    }

    public List<SkillDTO> search(String searchTerm) {
        return EntityMapper.toSkillDTOList(skillRepository.findByNameContainingIgnoreCase(searchTerm));
    }

    public boolean existsByCode(String code) {
        return skillRepository.existsByCode(code);
    }

    public boolean existsByCode(String code, Long excludeId) {
        return skillRepository.findByCode(code)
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
}
