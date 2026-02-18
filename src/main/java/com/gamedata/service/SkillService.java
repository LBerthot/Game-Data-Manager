package com.gamedata.service;

import com.gamedata.domain.dto.SkillDTO;
import com.gamedata.domain.entity.Skill;
import com.gamedata.domain.mapper.EntityMapper;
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

    @Transactional
    public SkillDTO create(SkillDTO dto) {
        log.info("Creating skill: {}", dto.name());
        validateSkill(dto);

        var skill = Skill.builder()
                .name(dto.name())
                .description(dto.description())
                .color(dto.color() != null ? dto.color() : "#3498db")
                .build();

        return EntityMapper.toDTO(skillRepository.save(skill));
    }

    @Transactional
    public SkillDTO update(SkillDTO dto) {
        log.info("Updating skill: {}", dto.id());
        validateSkill(dto);

        var skill = skillRepository.findById(dto.id()).orElseThrow(() -> new IllegalArgumentException("Skill not found: ".concat(dto.id().toString())));

        skill.setName(dto.name());
        skill.setDescription(dto.description());
        skill.setColor(dto.color() != null ? dto.color() : "#3498db");

        return EntityMapper.toDTO(skillRepository.save(skill));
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
        return EntityMapper.toSkillDTOList(skillRepository.findAllByOrderByNameAsc());
    }

    public List<SkillDTO> search(String searchTerm) {
        return EntityMapper.toSkillDTOList(skillRepository.findByNameContainingIgnoreCase(searchTerm));
    }

    private void validateSkill(SkillDTO dto) {
        if (dto.name() == null || dto.name().isBlank()) {
            throw new IllegalArgumentException("Skill name cannot be empty");
        }
    }
}
