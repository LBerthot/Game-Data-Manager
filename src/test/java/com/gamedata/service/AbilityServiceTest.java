package com.gamedata.service;

import com.gamedata.domain.dto.AbilityDTO;
import com.gamedata.domain.entity.Ability;
import com.gamedata.domain.entity.Skill;
import com.gamedata.persistence.repository.AbilityRepository;
import com.gamedata.persistence.repository.CharacteristicRepository;
import com.gamedata.persistence.repository.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AbilityServiceTest {

    @Mock
    private AbilityRepository abilityRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private CharacteristicRepository characteristicRepository;

    @Mock
    private VersionContextService versionContext;

    private AbilityService abilityService;

    private Skill testSkill;

    @BeforeEach
    void setUp() {
        when(versionContext.getActiveVersionId()).thenReturn(1L);
        abilityService = new AbilityService(abilityRepository, skillRepository, characteristicRepository, versionContext);
        testSkill = Skill.builder().id(1L).name("Combat").build();
    }

    // --- create ---

    @Test
    void create_shouldSaveAndReturnAbility() {
        var dto = AbilityDTO.builder().code("POWER_STRIKE").skillId(1L).name("Power Strike").description("A powerful strike")
                .unlockLevel(10).effectDescription("+10% damage").build();
        var saved = Ability.builder().id(1L).skill(testSkill).name("Power Strike")
                .description("A powerful strike").unlockLevel(10).effectDescription("+10% damage").build();

        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(abilityRepository.countBySkillIdAndVersionId(1L, 1L)).thenReturn(0L);
        when(abilityRepository.save(any(Ability.class))).thenReturn(saved);

        var result = abilityService.create(dto);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("Power Strike");
        assertThat(result.unlockLevel()).isEqualTo(10);
        verify(abilityRepository).save(any(Ability.class));
    }

    @Test
    void create_withLevel100_shouldSucceed() {
        var dto = AbilityDTO.builder().code("ULTIMATE").skillId(1L).name("Ultimate").unlockLevel(100).build();
        var saved = Ability.builder().id(1L).skill(testSkill).name("Ultimate").unlockLevel(100).build();

        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(abilityRepository.countBySkillIdAndVersionId(1L, 1L)).thenReturn(0L);
        when(abilityRepository.save(any(Ability.class))).thenReturn(saved);

        var result = abilityService.create(dto);

        assertThat(result.unlockLevel()).isEqualTo(100);
    }

    @Test
    void create_withEmptyName_shouldThrowException() {
        var dto = AbilityDTO.builder().code("STRIKE").skillId(1L).name("").unlockLevel(10).build();

        assertThatThrownBy(() -> abilityService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name cannot be empty");
    }

    @Test
    void create_withNullName_shouldThrowException() {
        var dto = AbilityDTO.builder().code("STRIKE").skillId(1L).name(null).unlockLevel(10).build();

        assertThatThrownBy(() -> abilityService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name cannot be empty");
    }

    @Test
    void create_withNullSkillId_shouldThrowException() {
        var dto = AbilityDTO.builder().code("STRIKE").skillId(null).name("Strike").unlockLevel(10).build();

        assertThatThrownBy(() -> abilityService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be linked to a skill");
    }

    @Test
    void create_withNonExistentSkill_shouldThrowException() {
        var dto = AbilityDTO.builder().code("STRIKE").skillId(999L).name("Strike").unlockLevel(10).build();

        when(skillRepository.findById(999L)).thenReturn(Optional.empty());
        when(abilityRepository.countBySkillIdAndVersionId(999L, 1L)).thenReturn(0L);

        assertThatThrownBy(() -> abilityService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Skill not found");
    }

    @Test
    void create_withLevelBelow10_shouldThrowException() {
        var dto = AbilityDTO.builder().code("STRIKE").skillId(1L).name("Strike").unlockLevel(5).build();

        assertThatThrownBy(() -> abilityService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between 10 and 100");
    }

    @Test
    void create_withLevelAbove100_shouldThrowException() {
        var dto = AbilityDTO.builder().code("STRIKE").skillId(1L).name("Strike").unlockLevel(110).build();

        assertThatThrownBy(() -> abilityService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between 10 and 100");
    }

    @Test
    void create_withNullLevel_shouldThrowException() {
        var dto = AbilityDTO.builder().code("STRIKE").skillId(1L).name("Strike").unlockLevel(null).build();

        assertThatThrownBy(() -> abilityService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between 10 and 100");
    }

    @Test
    void create_withLevelNotMultipleOf10_shouldThrowException() {
        var dto = AbilityDTO.builder().code("STRIKE").skillId(1L).name("Strike").unlockLevel(15).build();

        assertThatThrownBy(() -> abilityService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("multiple of 10");
    }

    @Test
    void create_withLevelNotMultipleOf10_25_shouldThrowException() {
        var dto = AbilityDTO.builder().code("STRIKE").skillId(1L).name("Strike").unlockLevel(25).build();

        assertThatThrownBy(() -> abilityService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("multiple of 10");
    }

    @Test
    void create_whenSkillAlreadyHas10Abilities_shouldThrowException() {
        var dto = AbilityDTO.builder().code("STRIKE").skillId(1L).name("Strike").unlockLevel(10).build();

        when(abilityRepository.countBySkillIdAndVersionId(1L, 1L)).thenReturn(10L);

        assertThatThrownBy(() -> abilityService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("more than 10 abilities");
    }

    @Test
    void create_whenSkillHas9Abilities_shouldSucceed() {
        var dto = AbilityDTO.builder().code("STRIKE").skillId(1L).name("Strike").unlockLevel(10).build();
        var saved = Ability.builder().id(1L).skill(testSkill).name("Strike").unlockLevel(10).build();

        when(abilityRepository.countBySkillIdAndVersionId(1L, 1L)).thenReturn(9L);
        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(abilityRepository.save(any(Ability.class))).thenReturn(saved);

        assertThatCode(() -> abilityService.create(dto)).doesNotThrowAnyException();
    }

    // --- update ---

    @Test
    void update_shouldUpdateAndReturnAbility() {
        var dto = AbilityDTO.builder().id(1L).code("UPDATED").skillId(1L).name("Updated Strike")
                .unlockLevel(20).effectDescription("Updated effect").build();
        var existing = Ability.builder().id(1L).skill(testSkill).name("Strike").unlockLevel(10).build();

        when(abilityRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(abilityRepository.countBySkillIdAndVersionId(1L, 1L)).thenReturn(1L);
        when(abilityRepository.save(any(Ability.class))).thenReturn(existing);

        var result = abilityService.update(dto);

        assertThat(result).isNotNull();
        verify(abilityRepository).save(any(Ability.class));
    }

    @Test
    void update_withNonExistentId_shouldThrowException() {
        var dto = AbilityDTO.builder().id(999L).code("STRIKE").skillId(1L).name("Strike").unlockLevel(10).build();

        when(abilityRepository.findById(999L)).thenReturn(Optional.empty());
        when(abilityRepository.countBySkillIdAndVersionId(1L, 1L)).thenReturn(0L);

        assertThatThrownBy(() -> abilityService.update(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void update_existingAbility_shouldNotCountTowardsLimit() {
        var dto = AbilityDTO.builder().id(1L).code("STRIKE").skillId(1L).name("Strike").unlockLevel(10).build();
        var existing = Ability.builder().id(1L).skill(testSkill).name("Strike").unlockLevel(10).build();

        when(abilityRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(skillRepository.findById(1L)).thenReturn(Optional.of(testSkill));
        when(abilityRepository.countBySkillIdAndVersionId(1L, 1L)).thenReturn(10L);
        when(abilityRepository.save(any(Ability.class))).thenReturn(existing);

        assertThatCode(() -> abilityService.update(dto)).doesNotThrowAnyException();
    }

    // --- delete ---

    @Test
    void delete_shouldCallRepository() {
        abilityService.delete(1L);

        verify(abilityRepository).deleteById(1L);
    }

    // --- findById ---

    @Test
    void findById_shouldReturnAbility() {
        var entity = Ability.builder().id(1L).skill(testSkill).name("Strike").unlockLevel(10).build();

        when(abilityRepository.findByIdWithRelations(1L)).thenReturn(Optional.of(entity));

        var result = abilityService.findById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().name()).isEqualTo("Strike");
    }

    @Test
    void findById_withNonExistentId_shouldReturnEmpty() {
        when(abilityRepository.findByIdWithRelations(999L)).thenReturn(Optional.empty());

        var result = abilityService.findById(999L);

        assertThat(result).isEmpty();
    }

    // --- findAll ---

    @Test
    void findAll_shouldReturnAllAbilities() {
        var a1 = Ability.builder().id(1L).skill(testSkill).name("Strike").unlockLevel(10).build();
        var a2 = Ability.builder().id(2L).skill(testSkill).name("Slash").unlockLevel(20).build();

        when(abilityRepository.findAllWithSkill(1L)).thenReturn(List.of(a1, a2));

        var result = abilityService.findAll();

        assertThat(result).hasSize(2);
    }

    @Test
    void findAll_withNoData_shouldReturnEmptyList() {
        when(abilityRepository.findAllWithSkill(1L)).thenReturn(List.of());

        var result = abilityService.findAll();

        assertThat(result).isEmpty();
    }

    // --- findBySkillId ---

    @Test
    void findBySkillId_shouldReturnAbilitiesForSkill() {
        var a1 = Ability.builder().id(1L).skill(testSkill).name("Strike").unlockLevel(10).build();

        when(abilityRepository.findBySkillIdWithSkill(1L, 1L)).thenReturn(List.of(a1));

        var result = abilityService.findBySkillId(1L);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().name()).isEqualTo("Strike");
    }

    @Test
    void findBySkillId_withNoAbilities_shouldReturnEmptyList() {
        when(abilityRepository.findBySkillIdWithSkill(1L, 1L)).thenReturn(List.of());

        var result = abilityService.findBySkillId(1L);

        assertThat(result).isEmpty();
    }
}
