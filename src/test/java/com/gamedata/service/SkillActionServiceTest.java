package com.gamedata.service;

import com.gamedata.domain.dto.ActionCharacteristicDistributionDTO;
import com.gamedata.domain.dto.SkillActionDTO;
import com.gamedata.domain.entity.Characteristic;
import com.gamedata.domain.entity.Skill;
import com.gamedata.domain.entity.SkillAction;
import com.gamedata.persistence.repository.CharacteristicRepository;
import com.gamedata.persistence.repository.SkillActionRepository;
import com.gamedata.persistence.repository.SkillRepository;
import jakarta.persistence.EntityManager;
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
class SkillActionServiceTest {

    @Mock
    private SkillActionRepository skillActionRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private CharacteristicRepository characteristicRepository;

    @Mock
    private EntityManager entityManager;

    private SkillActionService skillActionService;

    private Skill testSkill;
    private Characteristic testCharacteristic;

    @BeforeEach
    void setUp() {
        skillActionService = new SkillActionService(skillActionRepository, skillRepository, characteristicRepository, entityManager);
        testSkill = Skill.builder().id(1L).name("Combat").build();
        testCharacteristic = Characteristic.builder().id(10L).code("FOR").name("Force").build();
    }

    // --- create ---

    @Test
    void create_shouldSaveAndReturnAction() {
        var dto = SkillActionDTO.builder().code("SLASH").skillId(1L).name("Slash").description("A slash attack")
                .baseXp(15.0).tierModifier(0.10).distributions(List.of()).build();
        var saved = SkillAction.builder().id(1L).skill(testSkill).name("Slash")
                .description("A slash attack").baseXp(15.0).tierModifier(0.10).build();

        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(skillActionRepository.save(any(SkillAction.class))).thenReturn(saved);

        var result = skillActionService.create(dto);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("Slash");
        assertThat(result.baseXp()).isEqualTo(15.0);
        verify(skillActionRepository, times(2)).save(any(SkillAction.class));
    }

    @Test
    void create_withNullBaseXp_shouldUseDefault() {
        var dto = SkillActionDTO.builder().code("SLASH").skillId(1L).name("Slash").baseXp(null).tierModifier(null)
                .usageFrequency(null).distributions(List.of()).build();
        var saved = SkillAction.builder().id(1L).skill(testSkill).name("Slash").baseXp(10.0).tierModifier(2.0)
                .usageFrequency(3).build();

        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(skillActionRepository.save(any(SkillAction.class))).thenReturn(saved);

        var result = skillActionService.create(dto);

        assertThat(result.baseXp()).isEqualTo(10.0);
        assertThat(result.tierModifier()).isEqualTo(2.0);
        assertThat(result.usageFrequency()).isEqualTo(3);
    }

    @Test
    void create_withUsageFrequency_shouldPersistValue() {
        var dto = SkillActionDTO.builder().code("SLASH").skillId(1L).name("Slash").baseXp(15.0)
                .tierModifier(0.10).usageFrequency(5).distributions(List.of()).build();
        var saved = SkillAction.builder().id(1L).skill(testSkill).name("Slash").baseXp(15.0)
                .tierModifier(0.10).usageFrequency(5).build();

        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(skillActionRepository.save(any(SkillAction.class))).thenReturn(saved);

        var result = skillActionService.create(dto);

        assertThat(result.usageFrequency()).isEqualTo(5);
    }

    @Test
    void create_withDistributions_shouldSyncDistributions() {
        var distDto = new ActionCharacteristicDistributionDTO(null, 10L, "FOR", 100.0);
        var dto = SkillActionDTO.builder().code("SLASH").skillId(1L).name("Slash")
                .distributions(List.of(distDto)).build();
        var saved = SkillAction.builder().id(1L).skill(testSkill).name("Slash").build();

        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(characteristicRepository.findById(10L)).thenReturn(Optional.of(testCharacteristic));
        when(skillActionRepository.save(any(SkillAction.class))).thenReturn(saved);

        var result = skillActionService.create(dto);

        assertThat(result).isNotNull();
        verify(characteristicRepository).findById(10L);
    }

    @Test
    void create_withEmptyName_shouldThrowException() {
        var dto = SkillActionDTO.builder().code("SLASH").skillId(1L).name("").build();

        assertThatThrownBy(() -> skillActionService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name cannot be empty");
    }

    @Test
    void create_withNullName_shouldThrowException() {
        var dto = SkillActionDTO.builder().code("SLASH").skillId(1L).name(null).build();

        assertThatThrownBy(() -> skillActionService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name cannot be empty");
    }

    @Test
    void create_withNullSkillId_shouldThrowException() {
        var dto = SkillActionDTO.builder().code("SLASH").skillId(null).name("Slash").build();

        assertThatThrownBy(() -> skillActionService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be linked to a skill");
    }

    @Test
    void create_withNonExistentSkill_shouldThrowException() {
        var dto = SkillActionDTO.builder().code("SLASH").skillId(999L).name("Slash").distributions(List.of()).build();

        when(skillRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> skillActionService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Skill not found");
    }

    @Test
    void create_withNonExistentCharacteristicInDistribution_shouldThrowException() {
        var distDto = new ActionCharacteristicDistributionDTO(null, 999L, "XXX", 100.0);
        var dto = SkillActionDTO.builder().code("SLASH").skillId(1L).name("Slash")
                .distributions(List.of(distDto)).build();
        var saved = SkillAction.builder().id(1L).skill(testSkill).name("Slash").build();

        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(skillActionRepository.save(any(SkillAction.class))).thenReturn(saved);
        when(characteristicRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> skillActionService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Characteristic not found");
    }

    @Test
    void create_withNullDistributions_shouldNotFail() {
        var dto = SkillActionDTO.builder().code("SLASH").skillId(1L).name("Slash").distributions(null).build();
        var saved = SkillAction.builder().id(1L).skill(testSkill).name("Slash").build();

        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(skillActionRepository.save(any(SkillAction.class))).thenReturn(saved);

        assertThatCode(() -> skillActionService.create(dto)).doesNotThrowAnyException();
    }

    // --- update ---

    @Test
    void update_shouldUpdateAndReturnAction() {
        var dto = SkillActionDTO.builder().id(1L).code("UPDATED").skillId(1L).name("Updated Slash")
                .baseXp(20.0).tierModifier(0.15).distributions(List.of()).build();
        var existing = SkillAction.builder().id(1L).skill(testSkill).name("Slash").baseXp(10.0).build();

        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(skillActionRepository.findByIdWithDistributions(1L)).thenReturn(Optional.of(existing));
        when(skillActionRepository.save(any(SkillAction.class))).thenReturn(existing);

        var result = skillActionService.update(dto);

        assertThat(result).isNotNull();
        verify(skillActionRepository).save(any(SkillAction.class));
    }

    @Test
    void update_shouldUpdateUsageFrequency() {
        var dto = SkillActionDTO.builder().id(1L).code("SLASH").skillId(1L).name("Slash")
                .baseXp(10.0).tierModifier(0.10).usageFrequency(5).distributions(List.of()).build();
        var existing = SkillAction.builder().id(1L).skill(testSkill).name("Slash")
                .baseXp(10.0).usageFrequency(3).build();

        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(skillActionRepository.findByIdWithDistributions(1L)).thenReturn(Optional.of(existing));
        when(skillActionRepository.save(any(SkillAction.class))).thenAnswer(inv -> inv.getArgument(0));

        var result = skillActionService.update(dto);

        assertThat(result).isNotNull();
        assertThat(existing.getUsageFrequency()).isEqualTo(5);
    }

    @Test
    void update_shouldChangeSkillWhenSkillIdChanges() {
        var newSkill = Skill.builder().id(2L).name("Mining").build();
        var dto = SkillActionDTO.builder().id(1L).code("SLASH").skillId(2L).name("Slash")
                .baseXp(10.0).tierModifier(0.10).usageFrequency(3).distributions(List.of()).build();
        var existing = SkillAction.builder().id(1L).skill(testSkill).name("Slash").build();

        when(skillRepository.findById(2L)).thenReturn(Optional.of(newSkill));
        when(skillActionRepository.findByIdWithDistributions(1L)).thenReturn(Optional.of(existing));
        when(skillActionRepository.save(any(SkillAction.class))).thenAnswer(inv -> inv.getArgument(0));

        var result = skillActionService.update(dto);

        assertThat(result).isNotNull();
        assertThat(existing.getSkill()).isEqualTo(newSkill);
    }

    @Test
    void update_withNonExistentId_shouldThrowException() {
        var dto = SkillActionDTO.builder().id(999L).code("SLASH").skillId(1L).name("Slash").distributions(List.of()).build();

        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(skillActionRepository.findByIdWithDistributions(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> skillActionService.update(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void update_withDistributions_shouldSyncDistributions() {
        var distDto = new ActionCharacteristicDistributionDTO(null, 10L, "FOR", 100.0);
        var dto = SkillActionDTO.builder().id(1L).code("SLASH").skillId(1L).name("Slash")
                .distributions(List.of(distDto)).build();
        var existing = SkillAction.builder().id(1L).skill(testSkill).name("Slash").build();

        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(skillActionRepository.findByIdWithDistributions(1L)).thenReturn(Optional.of(existing));
        when(characteristicRepository.findById(10L)).thenReturn(Optional.of(testCharacteristic));
        when(skillActionRepository.save(any(SkillAction.class))).thenReturn(existing);

        var result = skillActionService.update(dto);

        assertThat(result).isNotNull();
        verify(characteristicRepository).findById(10L);
    }

    // --- delete ---

    @Test
    void delete_shouldCallRepository() {
        skillActionService.delete(1L);

        verify(skillActionRepository).deleteById(1L);
    }

    // --- findById ---

    @Test
    void findById_shouldReturnAction() {
        var entity = SkillAction.builder().id(1L).skill(testSkill).name("Slash").build();

        when(skillActionRepository.findByIdWithDistributions(1L)).thenReturn(Optional.of(entity));

        var result = skillActionService.findById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().name()).isEqualTo("Slash");
    }

    @Test
    void findById_withNonExistentId_shouldReturnEmpty() {
        when(skillActionRepository.findByIdWithDistributions(999L)).thenReturn(Optional.empty());

        var result = skillActionService.findById(999L);

        assertThat(result).isEmpty();
    }

    // --- findAll ---

    @Test
    void findAll_shouldReturnAllActions() {
        var a1 = SkillAction.builder().id(1L).skill(testSkill).name("Slash").build();
        var a2 = SkillAction.builder().id(2L).skill(testSkill).name("Stab").build();

        when(skillActionRepository.findAllWithDistributions()).thenReturn(List.of(a1, a2));

        var result = skillActionService.findAll();

        assertThat(result).hasSize(2);
    }

    @Test
    void findAll_withNoData_shouldReturnEmptyList() {
        when(skillActionRepository.findAllWithDistributions()).thenReturn(List.of());

        var result = skillActionService.findAll();

        assertThat(result).isEmpty();
    }

    // --- findBySkillId ---

    @Test
    void findBySkillId_shouldReturnActionsForSkill() {
        var entity = SkillAction.builder().id(1L).skill(testSkill).name("Slash").build();

        when(skillActionRepository.findBySkillIdWithDistributions(1L)).thenReturn(List.of(entity));

        var result = skillActionService.findBySkillId(1L);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().name()).isEqualTo("Slash");
    }

    @Test
    void findBySkillId_withNoActions_shouldReturnEmptyList() {
        when(skillActionRepository.findBySkillIdWithDistributions(1L)).thenReturn(List.of());

        var result = skillActionService.findBySkillId(1L);

        assertThat(result).isEmpty();
    }
}
