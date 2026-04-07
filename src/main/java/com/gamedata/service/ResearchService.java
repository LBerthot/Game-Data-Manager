package com.gamedata.service;

import com.gamedata.domain.dto.ResearchDTO;
import com.gamedata.domain.entity.Research;
import com.gamedata.domain.entity.Skill;
import com.gamedata.domain.mapper.EntityMapper;
import com.gamedata.persistence.repository.ResearchRepository;
import com.gamedata.persistence.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResearchService {
    private final ResearchRepository researchRepository;
    private final SkillRepository skillRepository;

    @Transactional
    public ResearchDTO create(ResearchDTO dto) {
        log.info("Creating research: {}", dto.name());
        validateResearch(dto);

        var research = Research.builder()
                .code(dto.code())
                .name(dto.name())
                .tier(dto.tier())
                .description(dto.description())
                .gameplayWeight(dto.gameplayWeight())
                .skill(resolveSkill(dto.skillId()))
                .prerequisites(resolvePrerequisites(dto.prerequisiteIds(), dto.id()))
                .build();

        var saved = researchRepository.save(research);
        return EntityMapper.toDTO(researchRepository.findByIdWithRelations(saved.getId()).orElse(saved));
    }

    @Transactional
    public ResearchDTO update(ResearchDTO dto) {
        log.info("Updating research: {}", dto.id());
        validateResearch(dto);

        var research = researchRepository.findByIdWithRelations(dto.id()).orElseThrow(() -> new IllegalArgumentException("Research not found: ".concat(dto.id().toString())));

        research.setCode(dto.code());
        research.setName(dto.name());
        research.setTier(dto.tier());
        research.setDescription(dto.description());
        research.setGameplayWeight(dto.gameplayWeight());
        research.setSkill(resolveSkill(dto.skillId()));
        research.setPrerequisites(resolvePrerequisites(dto.prerequisiteIds(), dto.id()));

        var updated = researchRepository.save(research);
        return EntityMapper.toDTO(researchRepository.findByIdWithRelations(updated.getId()).orElse(updated));
    }

    private Skill resolveSkill(Long skillId) {
        if (skillId == null) return null;
        return skillRepository.findById(skillId).orElseThrow(() -> new IllegalArgumentException("Skill not found: ".concat(skillId.toString())));
    }

    private Set<Research> resolvePrerequisites(Set<Long> ids, Long currentId) {
        if (ids == null || ids.isEmpty()) return new HashSet<>();
        return ids.stream()
                .filter(id -> !id.equals(currentId))
                .map(researchRepository::findById)
                .flatMap(Optional::stream)
                .collect(java.util.stream.Collectors.toCollection(HashSet::new));
    }

    @Transactional
    public void delete(Long id) {
        log.info("Deleting research: {}", id);
        researchRepository.deleteById(id);
    }

    public Optional<ResearchDTO> findById(Long id) {
        return researchRepository.findByIdWithRelations(id).map(EntityMapper::toDTO);
    }

    @Transactional(readOnly = true)
    public List<ResearchDTO> findAll() {
        var researches = researchRepository.findAllWithSkillAndPrerequisites();
        if (!researches.isEmpty()) {
            researchRepository.fetchUnlockedItems(researches);
        }
        List<ResearchDTO> dtos = EntityMapper.toResearchDTOList(researches);
        
        // Recalculate weights dynamically
        return dtos.stream().map(dto -> {
            long childCount = dtos.stream()
                    .filter(r -> r.prerequisiteIds().contains(dto.id()))
                    .count();
            double calculatedWeight = dto.unlockedItemCount() * 3.0 + childCount * 5.0;
            return new ResearchDTO(
                    dto.id(), dto.code(), dto.name(), dto.tier(), dto.description(),
                    dto.skillId(), dto.skillName(), dto.prerequisiteIds(), dto.prerequisiteNames(),
                    dto.unlockedItemCount(), dto.unlockedItemNames(), calculatedWeight
            );
        }).toList();
    }

    public List<ResearchDTO> findByTier(Integer tier) {
        return EntityMapper.toResearchDTOList(researchRepository.findByTierWithSkill(tier));
    }

    public List<ResearchDTO> findBySkill(Long skillId) {
        return EntityMapper.toResearchDTOList(researchRepository.findBySkillIdWithSkill(skillId));
    }

    public List<ResearchDTO> search(String searchTerm) {
        return EntityMapper.toResearchDTOList(researchRepository.findByNameContainingWithSkill(searchTerm));
    }

    public List<ResearchDTO> findRootResearches() {
        return EntityMapper.toResearchDTOList(researchRepository.findRootResearches());
    }

    public List<ResearchDTO> findResearchesUnlockedBy(Long researchId) {
        return EntityMapper.toResearchDTOList(researchRepository.findResearchesUnlockedBy(researchId));
    }

    public List<ResearchDTO> findIsolatedResearches() {
        return EntityMapper.toResearchDTOList(researchRepository.findIsolatedResearches());
    }

    public boolean existsByCode(String code) {
        return researchRepository.existsByCode(code);
    }

    public boolean existsByCode(String code, Long excludeId) {
        return researchRepository.findByCode(code)
                .map(r -> !r.getId().equals(excludeId))
                .orElse(false);
    }

    private void validateResearch(ResearchDTO dto) {
        if (dto.code() == null || dto.code().isBlank()) {
            throw new IllegalArgumentException("Research code cannot be empty");
        }
        if (dto.name() == null || dto.name().isBlank()) {
            throw new IllegalArgumentException("Research name cannot be empty");
        }
        if (dto.tier() == null || dto.tier() < 1 || dto.tier() > 6) {
            throw new IllegalArgumentException("Research tier must be between 1 and 6");
        }
    }
}
