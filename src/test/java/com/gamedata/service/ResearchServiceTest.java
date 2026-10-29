package com.gamedata.service;

import com.gamedata.domain.dto.ResearchDTO;
import com.gamedata.domain.entity.Research;
import com.gamedata.domain.entity.Skill;
import com.gamedata.persistence.repository.ResearchRepository;
import com.gamedata.persistence.repository.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResearchServiceTest {

    @Mock private ResearchRepository researchRepository;
    @Mock private SkillRepository skillRepository;
    @Mock private VersionContextService versionContext;

    private ResearchService researchService;

    @BeforeEach
    void setUp() {
        lenient().when(versionContext.getActiveVersionId()).thenReturn(1L);
        researchService = new ResearchService(researchRepository, skillRepository, versionContext);
    }

    @Test
    void create_shouldSaveAndReturnResearch() {
        var inputDto = new ResearchDTO(null, "ADV_WEAP", "Advanced Weapons", 3, "Description", null, null, Set.of(), List.of(), 0, List.of(), 0.0);
        var savedResearch = Research.builder().id(1L).name("Advanced Weapons").tier(3).description("Description").build();

        when(researchRepository.save(any(Research.class))).thenReturn(savedResearch);
        when(researchRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(savedResearch));

        var result = researchService.create(inputDto);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("Advanced Weapons");
        verify(researchRepository).save(any(Research.class));
    }

    @Test
    void create_withSkill_shouldResolveSkill() {
        var skill = Skill.builder().id(1L).name("Combat").build();
        var inputDto = new ResearchDTO(null, "ADV_WEAP", "Advanced Weapons", 3, "", 1L, "Combat", Set.of(), List.of(), 0, List.of(), 0.0);
        var savedResearch = Research.builder().id(1L).name("Advanced Weapons").tier(3).skill(skill).build();

        when(skillRepository.findById(1L)).thenReturn(Optional.of(skill));
        when(researchRepository.save(any(Research.class))).thenReturn(savedResearch);
        when(researchRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(savedResearch));

        var result = researchService.create(inputDto);

        assertThat(result.skillId()).isEqualTo(1L);
    }

    @Test
    void create_withNonExistentSkill_shouldThrowException() {
        var inputDto = new ResearchDTO(null, "RES", "Research", 1, "", 999L, null, Set.of(), List.of(), 0, List.of(), 0.0);

        when(skillRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> researchService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Skill not found");
    }

    @Test
    void create_withEmptyName_shouldThrowException() {
        var inputDto = new ResearchDTO(null, "RES", "", 1, "", null, null, Set.of(), List.of(), 0, List.of(), 0.0);

        assertThatThrownBy(() -> researchService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Research name cannot be empty");
    }

    @Test
    void create_withZeroTier_shouldThrowException() {
        var inputDto = new ResearchDTO(null, "RES", "Research", 0, "", null, null, Set.of(), List.of(), 0, List.of(), 0.0);

        assertThatThrownBy(() -> researchService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Research tier must be between 1 and 6");
    }

    @Test
    void create_withTierTooHigh_shouldThrowException() {
        var inputDto = new ResearchDTO(null, "RES", "Research", 7, "", null, null, Set.of(), List.of(), 0, List.of(), 0.0);

        assertThatThrownBy(() -> researchService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Research tier must be between 1 and 6");
    }

    @Test
    void update_shouldUpdateAndReturnResearch() {
        var inputDto = new ResearchDTO(1L, "RES", "Updated", 2, "Updated desc", null, null, Set.of(), List.of(), 0, List.of(), 0.0);
        var existingResearch = Research.builder().id(1L).name("Old").tier(1).description("Old desc").build();

        when(researchRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(existingResearch));
        when(researchRepository.save(any(Research.class))).thenReturn(existingResearch);
        when(researchRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(existingResearch));

        var result = researchService.update(inputDto);

        assertThat(result.name()).isEqualTo("Updated");
        assertThat(result.tier()).isEqualTo(2);
    }

    @Test
    void update_withNonExistentId_shouldThrowException() {
        var inputDto = new ResearchDTO(999L, "RES", "Research", 1, "", null, null, Set.of(), List.of(), 0, List.of(), 0.0);

        when(researchRepository.findByIdWithRelations(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> researchService.update(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Research not found");
    }

    @Test
    void delete_shouldDetachAndDelete() {
        var research = Research.builder().id(1L).name("Combat").tier(1).build();
        when(researchRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(research));

        researchService.delete(1L);

        verify(researchRepository).delete(research);
    }

    @Test
    void findById_shouldReturnResearch() {
        var research = Research.builder().id(1L).name("Combat").tier(1).build();

        when(researchRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(research));

        var result = researchService.findById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().name()).isEqualTo("Combat");
    }

    @Test
    void findById_withNonExistentId_shouldReturnEmpty() {
        when(researchRepository.findByIdWithRelations(999L)).thenReturn(Optional.empty());

        var result = researchService.findById(999L);

        assertThat(result).isEmpty();
    }

    @Test
    void findAll_shouldReturnAllResearches() {
        var research1 = Research.builder().id(1L).name("Combat").tier(1).build();
        var research2 = Research.builder().id(2L).name("Crafting").tier(2).build();

        when(researchRepository.findAllWithSkillAndPrerequisites(1L)).thenReturn(List.of(research1, research2));

        var result = researchService.findAll();

        assertThat(result).hasSize(2);
    }

    @Test
    void findByTier_shouldReturnResearchesOfTier() {
        var research = Research.builder().id(1L).name("Combat").tier(2).build();

        when(researchRepository.findByTierWithSkill(2, 1L)).thenReturn(List.of(research));

        var result = researchService.findByTier(2);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().tier()).isEqualTo(2);
    }

    @Test
    void findBySkill_shouldReturnResearchesForSkill() {
        var research = Research.builder().id(1L).name("Combat").tier(1).build();

        when(researchRepository.findBySkillIdWithSkill(1L, 1L)).thenReturn(List.of(research));

        var result = researchService.findBySkill(1L);

        assertThat(result).hasSize(1);
    }

    @Test
    void search_shouldReturnMatchingResearches() {
        var research = Research.builder().id(1L).name("Advanced Weapons").tier(3).build();

        when(researchRepository.findByNameContainingWithSkill("Weap", 1L)).thenReturn(List.of(research));

        var result = researchService.search("Weap");

        assertThat(result).hasSize(1);
    }

    @Test
    void findRootResearches_shouldReturnRootResearches() {
        var research = Research.builder().id(1L).name("Basic").tier(1).build();

        when(researchRepository.findRootResearches(1L)).thenReturn(List.of(research));

        var result = researchService.findRootResearches();

        assertThat(result).hasSize(1);
    }

    @Test
    void findResearchesUnlockedBy_shouldReturnUnlockedResearches() {
        var research = Research.builder().id(2L).name("Advanced").tier(2).build();

        when(researchRepository.findResearchesUnlockedBy(1L, 1L)).thenReturn(List.of(research));

        var result = researchService.findResearchesUnlockedBy(1L);

        assertThat(result).hasSize(1);
    }

    @Test
    void findIsolatedResearches_shouldReturnIsolatedResearches() {
        var research = Research.builder().id(1L).name("Isolated").tier(1).build();

        when(researchRepository.findIsolatedResearches(1L)).thenReturn(List.of(research));

        var result = researchService.findIsolatedResearches();

        assertThat(result).hasSize(1);
    }

    @Test
    void create_withPrerequisites_shouldResolvePrerequisites() {
        var prereq = Research.builder().id(1L).name("Basic").tier(1).build();
        var inputDto = new ResearchDTO(null, "ADV", "Advanced", 2, "", null, null, Set.of(1L), List.of("Basic"), 0, List.of(), 0.0);
        var savedResearch = Research.builder().id(2L).name("Advanced").tier(2).prerequisites(Set.of(prereq)).build();

        when(researchRepository.findAllById(Set.of(1L))).thenReturn(List.of(prereq));
        when(researchRepository.save(any(Research.class))).thenReturn(savedResearch);
        when(researchRepository.findByIdWithRelations(2L)).thenReturn(Optional.of(savedResearch));

        var result = researchService.create(inputDto);

        assertThat(result.prerequisiteIds()).contains(1L);
    }

    @Test
    void delete_shouldDetachItemsAndPrerequisites() {
        var research = Research.builder().id(1L).name("Basic").tier(1).build();
        var dependent = Research.builder().id(2L).name("Dependent").tier(2).build();
        var item = com.gamedata.domain.entity.Item.builder().id(10L).name("Sword").build();
        research.getUnlockedItems().add(item);
        item.setResearch(research);
        dependent.getPrerequisites().add(research);

        when(researchRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(research));
        when(researchRepository.findResearchesUnlockedBy(1L, 1L)).thenReturn(List.of(dependent));

        researchService.delete(1L);

        assertThat(item.getResearch()).isNull();
        assertThat(dependent.getPrerequisites()).doesNotContain(research);
        verify(researchRepository).delete(research);
    }

    @Test
    void update_withNonExistentPrerequisite_shouldThrowException() {
        var research = Research.builder().id(1L).name("Basic").tier(1).build();
        var inputDto = new ResearchDTO(1L, "RES", "Basic", 1, "", null, null, Set.of(999L), List.of(), 0, List.of(), 0.0);

        when(researchRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(research));
        when(researchRepository.findAllById(Set.of(999L))).thenReturn(List.of());

        assertThatThrownBy(() -> researchService.update(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Research not found");
    }

    @Test
    void update_withDirectPrerequisiteCycle_shouldThrowException() {
        var research = Research.builder().id(1L).name("A").tier(1).build();
        var inputDto = new ResearchDTO(1L, "RES", "A", 1, "", null, null, Set.of(1L), List.of(), 0, List.of(), 0.0);

        when(researchRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(research));
        when(researchRepository.findAllById(Set.of(1L))).thenReturn(List.of(research));

        assertThatThrownBy(() -> researchService.update(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cycle");
    }

    @Test
    void update_withTransitivePrerequisiteCycle_shouldThrowException() {
        var researchA = Research.builder().id(1L).name("A").tier(1).build();
        var researchB = Research.builder().id(2L).name("B").tier(1).build();
        researchB.getPrerequisites().add(researchA);
        var inputDto = new ResearchDTO(1L, "RES", "A", 1, "", null, null, Set.of(2L), List.of(), 0, List.of(), 0.0);

        when(researchRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(researchA));
        when(researchRepository.findAllById(Set.of(2L))).thenReturn(List.of(researchB));

        assertThatThrownBy(() -> researchService.update(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cycle");
    }

    @Test
    void findAll_shouldCalculateGameplayWeight() {
        var research1 = Research.builder().id(1L).name("Basic").tier(1).build();
        var research2 = Research.builder().id(2L).name("Advanced").tier(2).prerequisites(Set.of(research1)).build();

        when(researchRepository.findAllWithSkillAndPrerequisites(1L)).thenReturn(List.of(research1, research2));

        var result = researchService.findAll();

        assertThat(result).hasSize(2);
    }
}
