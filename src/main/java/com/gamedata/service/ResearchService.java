package com.gamedata.service;

import com.gamedata.domain.DomainRules;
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

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResearchService {
    private final ResearchRepository researchRepository;
    private final SkillRepository skillRepository;
    private final VersionContextService versionContext;

    @Transactional
    public ResearchDTO create(ResearchDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Creating research: {}", dto.name());
        validateResearch(dto);
        validateCodeUnique(dto.code(), null);

        var research = Research.builder()
                .code(dto.code())
                .name(dto.name())
                .tier(dto.tier())
                .description(dto.description())
                .skill(resolveSkill(dto.skillId()))
                .prerequisites(resolvePrerequisites(dto.prerequisiteIds()))
                .build();

        versionContext.stampNew(research);
        var saved = researchRepository.save(research);
        return EntityMapper.toDTO(researchRepository.findByIdWithRelations(saved.getId()).orElse(saved));
    }

    @Transactional
    public ResearchDTO update(ResearchDTO dto) {
        versionContext.assertActiveVersionEditable();
        log.info("Updating research: {}", dto.id());
        validateResearch(dto);
        validateCodeUnique(dto.code(), dto.id());

        var research = researchRepository.findByIdWithRelations(dto.id()).orElseThrow(() -> new IllegalArgumentException("Research not found: %d".formatted(dto.id())));

        var prerequisites = resolvePrerequisites(dto.prerequisiteIds());
        validateNoPrerequisiteCycle(research, prerequisites);

        research.setCode(dto.code());
        research.setName(dto.name());
        research.setTier(dto.tier());
        research.setDescription(dto.description());
        research.setSkill(resolveSkill(dto.skillId()));
        research.setPrerequisites(prerequisites);
        research.markModifiedSinceParent();

        var updated = researchRepository.save(research);
        return EntityMapper.toDTO(researchRepository.findByIdWithRelations(updated.getId()).orElse(updated));
    }

    private Skill resolveSkill(Long skillId) {
        if (skillId == null) return null;
        return skillRepository.findById(skillId).orElseThrow(() -> new IllegalArgumentException("Skill not found: %d".formatted(skillId)));
    }

    /** Resolves prerequisite ids in one query; unknown ids are rejected instead of silently dropped. */
    private Set<Research> resolvePrerequisites(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) return new HashSet<>();
        var found = researchRepository.findAllById(ids);
        if (found.size() != ids.size()) {
            var foundIds = found.stream().map(Research::getId).collect(Collectors.toSet());
            var missingIds = ids.stream().filter(id -> !foundIds.contains(id)).toList();
            throw new IllegalArgumentException("Research not found: %s".formatted(missingIds));
        }
        return new HashSet<>(found);
    }

    /** Rejects any prerequisite assignment that would make the research depend on itself, directly or transitively. */
    private void validateNoPrerequisiteCycle(Research research, Set<Research> prerequisites) {
        var visited = new HashSet<Long>();
        var queue = new ArrayDeque<>(prerequisites);
        while (!queue.isEmpty()) {
            var current = queue.poll();
            if (Objects.equals(current.getId(), research.getId())) {
                throw new IllegalArgumentException("Prerequisite cycle detected: '%s' would transitively depend on itself".formatted(research.getName()));
            }
            if (current.getId() != null && visited.add(current.getId())) {
                queue.addAll(current.getPrerequisites());
            }
        }
    }

    @Transactional
    public void delete(Long id) {
        versionContext.assertActiveVersionEditable();
        log.info("Deleting research: {}", id);
        var research = researchRepository.findByIdWithRelations(id).orElseThrow(() -> new IllegalArgumentException("Research not found: %d".formatted(id)));

        // Unlink instead of cascading: dependents lose the prerequisite, items lose the research reference.
        researchRepository.findResearchesUnlockedBy(id, versionContext.getActiveVersionId()).forEach(dependent -> dependent.getPrerequisites().remove(research));
        research.getUnlockedItems().forEach(item -> item.setResearch(null));

        researchRepository.delete(research);
    }

    @Transactional(readOnly = true)
    public Optional<ResearchDTO> findById(Long id) {
        return researchRepository.findByIdWithRelations(id).map(EntityMapper::toDTO);
    }

    @Transactional(readOnly = true)
    public List<ResearchDTO> findAll() {
        var researches = researchRepository.findAllWithSkillAndPrerequisites(versionContext.getActiveVersionId());
        if (!researches.isEmpty()) {
            researchRepository.fetchUnlockedItems(researches);
            researchRepository.fetchUnlockedBy(researches);
        }
        return EntityMapper.toResearchDTOList(researches);
    }

    @Transactional(readOnly = true)
    public List<ResearchDTO> findByTier(Integer tier) {
        return EntityMapper.toResearchDTOList(researchRepository.findByTierWithSkill(tier, versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public List<ResearchDTO> findBySkill(Long skillId) {
        return EntityMapper.toResearchDTOList(researchRepository.findBySkillIdWithSkill(skillId, versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public List<ResearchDTO> search(String searchTerm) {
        return EntityMapper.toResearchDTOList(researchRepository.findByNameContainingWithSkill(searchTerm, versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public List<ResearchDTO> findRootResearches() {
        return EntityMapper.toResearchDTOList(researchRepository.findRootResearches(versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public List<ResearchDTO> findResearchesUnlockedBy(Long researchId) {
        return EntityMapper.toResearchDTOList(researchRepository.findResearchesUnlockedBy(researchId, versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public List<ResearchDTO> findIsolatedResearches() {
        return EntityMapper.toResearchDTOList(researchRepository.findIsolatedResearches(versionContext.getActiveVersionId()));
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code) {
        return researchRepository.existsByCodeAndVersionId(code, versionContext.getActiveVersionId());
    }

    @Transactional(readOnly = true)
    public boolean existsByCode(String code, Long excludeId) {
        return researchRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId())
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
        if (dto.tier() == null || dto.tier() < DomainRules.MIN_TIER || dto.tier() > DomainRules.MAX_TIER) {
            throw new IllegalArgumentException("Research tier must be between %d and %d".formatted(DomainRules.MIN_TIER, DomainRules.MAX_TIER));
        }
    }

    private void validateCodeUnique(String code, Long currentId) {
        researchRepository.findByCodeAndVersionId(code, versionContext.getActiveVersionId()).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new IllegalArgumentException("Research code '%s' already exists".formatted(code));
            }
        });
    }
}
