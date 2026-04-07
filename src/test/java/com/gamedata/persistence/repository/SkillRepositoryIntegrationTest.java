package com.gamedata.persistence.repository;

import com.gamedata.config.TestConfig;
import com.gamedata.domain.entity.Skill;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.*;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfig.class)
@Transactional
class SkillRepositoryIntegrationTest {

    @Autowired
    private SkillRepository skillRepository;

    @Test
    void save_shouldPersistSkill() {
        var skill = Skill.builder()
                .code("COMBAT")
                .name("Combat")
                .description("Combat skills")
                .color("#ff0000")
                .build();

        var saved = skillRepository.save(skill);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getName()).isEqualTo("Combat");
    }

    @Test
    void findByName_shouldReturnSkill() {
        var skill = Skill.builder().code("CRAFTING").name("Crafting").description("Crafting skills").color("#00ff00").build();
        skillRepository.save(skill);

        var found = skillRepository.findByName("Crafting");

        assertThat(found).isPresent();
        assertThat(found.get().getDescription()).isEqualTo("Crafting skills");
    }

    @Test
    void findByNameContainingIgnoreCase_shouldReturnMatchingSkills() {
        var skill1 = Skill.builder().code("COMBAT").name("Combat").description("Desc").color("#ff0000").build();
        var skill2 = Skill.builder().code("COMBINATION").name("COMBINATION").description("Desc").color("#00ff00").build();
        skillRepository.save(skill1);
        skillRepository.save(skill2);

        var found = skillRepository.findByNameContainingIgnoreCase("com");

        assertThat(found).hasSize(2);
    }

    @Test
    void findAllByOrderByNameAsc_shouldReturnOrderedSkills() {
        var skill1 = Skill.builder().code("LAST").name("Last").description("Desc").color("#ff0000").build();
        var skill2 = Skill.builder().code("FIRST").name("First").description("Desc").color("#00ff00").build();
        skillRepository.save(skill1);
        skillRepository.save(skill2);

        var found = skillRepository.findAllByOrderByNameAsc();

        // Verify ordering - First should come before Last
        var names = found.stream().map(Skill::getName).toList();
        var firstIndex = names.indexOf("First");
        var lastIndex = names.indexOf("Last");
        assertThat(firstIndex).isLessThan(lastIndex);
    }

    @Test
    void deleteById_shouldRemoveSkill() {
        var skill = Skill.builder().code("TODELETE").name("ToDelete").description("Desc").color("#ff0000").build();
        var saved = skillRepository.save(skill);

        skillRepository.deleteById(saved.getId());

        assertThat(skillRepository.findById(saved.getId())).isEmpty();
    }
}
