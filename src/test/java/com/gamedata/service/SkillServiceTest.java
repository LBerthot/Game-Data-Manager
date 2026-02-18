package com.gamedata.service;

import com.gamedata.domain.dto.SkillDTO;
import com.gamedata.domain.entity.Skill;
import com.gamedata.persistence.repository.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SkillServiceTest {

    @Mock
    private SkillRepository skillRepository;

    private SkillService skillService;

    @BeforeEach
    void setUp() {
        skillService = new SkillService(skillRepository);
    }

    @Test
    void create_shouldSaveAndReturnSkill() {
        SkillDTO inputDto = new SkillDTO(null, "Combat", "Combat skills", "#3498db");
        Skill savedSkill = new Skill("Combat", "Combat skills");
        savedSkill.setId(1L);

        when(skillRepository.save(any(Skill.class))).thenReturn(savedSkill);

        SkillDTO result = skillService.create(inputDto);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("Combat");
        assertThat(result.description()).isEqualTo("Combat skills");
        verify(skillRepository).save(any(Skill.class));
    }

    @Test
    void create_withEmptyName_shouldThrowException() {
        SkillDTO inputDto = new SkillDTO(null, "", "Description", "#3498db");

        assertThatThrownBy(() -> skillService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name cannot be empty");
    }

    @Test
    void create_withNullName_shouldThrowException() {
        SkillDTO inputDto = new SkillDTO(null, null, "Description", "#3498db");

        assertThatThrownBy(() -> skillService.create(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name cannot be empty");
    }

    @Test
    void update_shouldUpdateAndReturnSkill() {
        SkillDTO inputDto = new SkillDTO(1L, "Updated Combat", "Updated description", "#e74c3c");
        Skill existingSkill = new Skill("Combat", "Combat skills");
        existingSkill.setId(1L);

        when(skillRepository.findById(1L)).thenReturn(Optional.of(existingSkill));
        when(skillRepository.save(any(Skill.class))).thenReturn(existingSkill);

        SkillDTO result = skillService.update(inputDto);

        assertThat(result.name()).isEqualTo("Updated Combat");
        verify(skillRepository).save(any(Skill.class));
    }

    @Test
    void update_withNonExistentId_shouldThrowException() {
        SkillDTO inputDto = new SkillDTO(999L, "Name", "Description", "#3498db");

        when(skillRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> skillService.update(inputDto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void delete_shouldCallRepository() {
        skillService.delete(1L);

        verify(skillRepository).deleteById(1L);
    }

    @Test
    void findById_shouldReturnSkill() {
        Skill skill = new Skill("Combat", "Combat skills");
        skill.setId(1L);

        when(skillRepository.findById(1L)).thenReturn(Optional.of(skill));

        Optional<SkillDTO> result = skillService.findById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().name()).isEqualTo("Combat");
    }

    @Test
    void findById_withNonExistentId_shouldReturnEmpty() {
        when(skillRepository.findById(999L)).thenReturn(Optional.empty());

        Optional<SkillDTO> result = skillService.findById(999L);

        assertThat(result).isEmpty();
    }

    @Test
    void findAll_shouldReturnAllSkills() {
        Skill skill1 = new Skill("Combat", "Combat skills");
        skill1.setId(1L);
        Skill skill2 = new Skill("Crafting", "Crafting skills");
        skill2.setId(2L);

        when(skillRepository.findAllByOrderByNameAsc()).thenReturn(List.of(skill1, skill2));

        List<SkillDTO> result = skillService.findAll();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).name()).isEqualTo("Combat");
        assertThat(result.get(1).name()).isEqualTo("Crafting");
    }

    @Test
    void search_shouldReturnMatchingSkills() {
        Skill skill = new Skill("Combat", "Combat skills");
        skill.setId(1L);

        when(skillRepository.findByNameContainingIgnoreCase("Comb")).thenReturn(List.of(skill));

        List<SkillDTO> result = skillService.search("Comb");

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().name()).isEqualTo("Combat");
    }
}
