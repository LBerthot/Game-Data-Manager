package com.gamedata.service;

import com.gamedata.domain.dto.CharacteristicDTO;
import com.gamedata.domain.entity.Characteristic;
import com.gamedata.persistence.repository.AbilityRepository;
import com.gamedata.persistence.repository.CharacteristicRepository;
import com.gamedata.persistence.repository.SkillActionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CharacteristicServiceTest {

    @Mock
    private CharacteristicRepository characteristicRepository;

    @Mock
    private AbilityRepository abilityRepository;

    @Mock
    private SkillActionRepository skillActionRepository;

    @Mock
    private VersionContextService versionContext;

    private CharacteristicService characteristicService;

    @BeforeEach
    void setUp() {
        lenient().when(versionContext.getActiveVersionId()).thenReturn(1L);
        characteristicService = new CharacteristicService(characteristicRepository, abilityRepository, skillActionRepository, versionContext);
    }

    // --- create ---

    @Test
    void create_shouldSaveAndReturnCharacteristic() {
        var dto = CharacteristicDTO.builder().code("FOR").name("Force").description("Physical strength").color("#ff0000").build();
        var saved = Characteristic.builder().id(1L).code("FOR").name("Force").description("Physical strength").color("#ff0000").build();

        when(characteristicRepository.findByCodeAndVersionId("FOR", 1L)).thenReturn(Optional.empty());
        when(characteristicRepository.save(any(Characteristic.class))).thenReturn(saved);

        var result = characteristicService.create(dto);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.code()).isEqualTo("FOR");
        assertThat(result.name()).isEqualTo("Force");
        verify(characteristicRepository).save(any(Characteristic.class));
    }

    @Test
    void create_shouldUppercaseCode() {
        var dto = CharacteristicDTO.builder().code("agi").name("Agility").build();
        var saved = Characteristic.builder().id(1L).code("AGI").name("Agility").build();

        when(characteristicRepository.findByCodeAndVersionId("AGI", 1L)).thenReturn(Optional.empty());
        when(characteristicRepository.save(any(Characteristic.class))).thenReturn(saved);

        var result = characteristicService.create(dto);

        assertThat(result.code()).isEqualTo("AGI");
    }

    @Test
    void create_withDefaultColor_shouldUseDefault() {
        var dto = CharacteristicDTO.builder().code("FOR").name("Force").color(null).build();
        var saved = Characteristic.builder().id(1L).code("FOR").name("Force").color("#e74c3c").build();

        when(characteristicRepository.findByCodeAndVersionId("FOR", 1L)).thenReturn(Optional.empty());
        when(characteristicRepository.save(any(Characteristic.class))).thenReturn(saved);

        var result = characteristicService.create(dto);

        assertThat(result.color()).isEqualTo("#e74c3c");
    }

    @Test
    void create_withEmptyCode_shouldThrowException() {
        var dto = CharacteristicDTO.builder().code("").name("Force").build();

        assertThatThrownBy(() -> characteristicService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("code cannot be empty");
    }

    @Test
    void create_withNullCode_shouldThrowException() {
        var dto = CharacteristicDTO.builder().code(null).name("Force").build();

        assertThatThrownBy(() -> characteristicService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("code cannot be empty");
    }

    @Test
    void create_withCodeTooShort_shouldThrowException() {
        var dto = CharacteristicDTO.builder().code("F").name("Force").build();

        assertThatThrownBy(() -> characteristicService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("2-4 characters");
    }

    @Test
    void create_withCodeTooLong_shouldThrowException() {
        var dto = CharacteristicDTO.builder().code("FORCE").name("Force").build();

        assertThatThrownBy(() -> characteristicService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("2-4 characters");
    }

    @Test
    void create_withCodeContainingNumbers_shouldThrowException() {
        var dto = CharacteristicDTO.builder().code("F1R").name("Force").build();

        assertThatThrownBy(() -> characteristicService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("only letters");
    }

    @Test
    void create_withEmptyName_shouldThrowException() {
        var dto = CharacteristicDTO.builder().code("FOR").name("").build();

        assertThatThrownBy(() -> characteristicService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name cannot be empty");
    }

    @Test
    void create_withNullName_shouldThrowException() {
        var dto = CharacteristicDTO.builder().code("FOR").name(null).build();

        assertThatThrownBy(() -> characteristicService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name cannot be empty");
    }

    @Test
    void create_withDuplicateCode_shouldThrowException() {
        var dto = CharacteristicDTO.builder().code("FOR").name("Force").build();
        var existing = Characteristic.builder().id(99L).code("FOR").name("Existing").build();

        when(characteristicRepository.findByCodeAndVersionId("FOR", 1L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> characteristicService.create(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already exists");
    }

    // --- update ---

    @Test
    void update_shouldUpdateAndReturnCharacteristic() {
        var dto = CharacteristicDTO.builder().id(1L).code("AGI").name("Agility Updated").description("Updated desc").color("#00ff00").build();
        var existing = Characteristic.builder().id(1L).code("FOR").name("Force").build();

        when(characteristicRepository.findByCodeAndVersionId("AGI", 1L)).thenReturn(Optional.empty());
        when(characteristicRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(characteristicRepository.save(any(Characteristic.class))).thenReturn(existing);

        var result = characteristicService.update(dto);

        assertThat(result).isNotNull();
        verify(characteristicRepository).save(any(Characteristic.class));
    }

    @Test
    void update_withSameCode_shouldAllowUpdate() {
        var dto = CharacteristicDTO.builder().id(1L).code("FOR").name("Force Updated").build();
        var existing = Characteristic.builder().id(1L).code("FOR").name("Force").build();

        when(characteristicRepository.findByCodeAndVersionId("FOR", 1L)).thenReturn(Optional.of(existing));
        when(characteristicRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(characteristicRepository.save(any(Characteristic.class))).thenReturn(existing);

        assertThatCode(() -> characteristicService.update(dto)).doesNotThrowAnyException();
    }

    @Test
    void update_withNonExistentId_shouldThrowException() {
        var dto = CharacteristicDTO.builder().id(999L).code("FOR").name("Force").build();

        when(characteristicRepository.findByCodeAndVersionId("FOR", 1L)).thenReturn(Optional.empty());
        when(characteristicRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> characteristicService.update(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void update_withDuplicateCodeFromOther_shouldThrowException() {
        var dto = CharacteristicDTO.builder().id(1L).code("AGI").name("Force").build();
        var otherExisting = Characteristic.builder().id(2L).code("AGI").name("Agility").build();

        when(characteristicRepository.findByCodeAndVersionId("AGI", 1L)).thenReturn(Optional.of(otherExisting));

        assertThatThrownBy(() -> characteristicService.update(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already exists");
    }

    // --- delete ---

    @Test
    void delete_shouldCallRepository() {
        characteristicService.delete(1L);

        verify(characteristicRepository).deleteById(1L);
    }

    // --- findById ---

    @Test
    void findById_shouldReturnCharacteristic() {
        var entity = Characteristic.builder().id(1L).code("FOR").name("Force").build();

        when(characteristicRepository.findByIdWithLinkedSkills(1L)).thenReturn(Optional.of(entity));

        var result = characteristicService.findById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().code()).isEqualTo("FOR");
    }

    @Test
    void findById_withNonExistentId_shouldReturnEmpty() {
        when(characteristicRepository.findByIdWithLinkedSkills(999L)).thenReturn(Optional.empty());

        var result = characteristicService.findById(999L);

        assertThat(result).isEmpty();
    }

    // --- findAll ---

    @Test
    void findAll_shouldReturnAllOrderedByCode() {
        var c1 = Characteristic.builder().id(1L).code("AGI").name("Agility").build();
        var c2 = Characteristic.builder().id(2L).code("FOR").name("Force").build();

        when(characteristicRepository.findAllWithLinkedSkills(1L)).thenReturn(List.of(c1, c2));

        var result = characteristicService.findAll();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).code()).isEqualTo("AGI");
        assertThat(result.get(1).code()).isEqualTo("FOR");
    }

    @Test
    void findAll_shouldFillUsageCounts() {
        var characteristic = Characteristic.builder().id(1L).code("FOR").name("Force").build();
        var link = com.gamedata.domain.entity.SkillCharacteristicLink.builder()
                .skill(com.gamedata.domain.entity.Skill.builder().id(1L).name("Combat").build())
                .characteristic(characteristic)
                .build();
        characteristic.getLinkedSkills().add(link);

        when(characteristicRepository.findAllWithLinkedSkills(1L)).thenReturn(List.of(characteristic));
        when(skillActionRepository.countActionsPerCharacteristic(1L)).thenReturn(List.<Object[]>of(new Object[]{1L, 4L}));
        when(abilityRepository.countPerCharacteristic(1L)).thenReturn(List.<Object[]>of(new Object[]{1L, 2L}));

        var result = characteristicService.findAll();

        assertThat(result.getFirst().linkedSkillCount()).isEqualTo(1);
        assertThat(result.getFirst().linkedActionCount()).isEqualTo(4);
        assertThat(result.getFirst().linkedAbilityCount()).isEqualTo(2);
    }

    @Test
    void findAll_withNoData_shouldReturnEmptyList() {
        when(characteristicRepository.findAllWithLinkedSkills(1L)).thenReturn(List.of());

        var result = characteristicService.findAll();

        assertThat(result).isEmpty();
    }

    // --- search ---

    @Test
    void search_shouldReturnMatchingCharacteristics() {
        var entity = Characteristic.builder().id(1L).code("FOR").name("Force").build();

        when(characteristicRepository.findByVersionIdAndNameContainingIgnoreCase(1L, "For")).thenReturn(List.of(entity));

        var result = characteristicService.search("For");

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().name()).isEqualTo("Force");
    }

    @Test
    void search_withNoMatch_shouldReturnEmptyList() {
        when(characteristicRepository.findByVersionIdAndNameContainingIgnoreCase(1L, "xyz")).thenReturn(List.of());

        var result = characteristicService.search("xyz");

        assertThat(result).isEmpty();
    }
}
