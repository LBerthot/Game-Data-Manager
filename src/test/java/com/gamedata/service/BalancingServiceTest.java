package com.gamedata.service;

import com.gamedata.domain.dto.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BalancingServiceTest {

    @Mock
    private ResearchService researchService;

    @Mock
    private ItemService itemService;

    @Mock
    private SkillService skillService;

    @Mock
    private CharacteristicService characteristicService;

    @Mock
    private AbilityService abilityService;

    @Mock
    private SkillActionService skillActionService;

    private BalancingService balancingService;

    @BeforeEach
    void setUp() {
        balancingService = new BalancingService(researchService, itemService, skillService, characteristicService, abilityService, skillActionService);
    }

    @Test
    void calculateGameplayWeight_shouldCalculateCorrectly() {
        ResearchDTO research = new ResearchDTO(
                1L, "ADV_WEAP", "Advanced Weapons", 3, "Description",
                1L, "Combat", Set.of(2L, 3L), List.of("Prereq1", "Prereq2"),
                5, List.of("Item1", "Item2", "Item3", "Item4", "Item5"), 0.0
        );
        // Child research that has research 1L as a prerequisite
        ResearchDTO childResearch = new ResearchDTO(
                2L, "CHILD", "Child", 4, "", null, "", Set.of(1L), List.of(), 0, List.of(), 0.0
        );
        List<ResearchDTO> allResearches = List.of(research, childResearch);

        double weight = balancingService.calculateGameplayWeight(research, allResearches);

        // itemWeight = 5 * 3 = 15
        // childResearchWeight = 1 * 5 = 5
        // total = 20
        assertThat(weight).isEqualTo(20.0);
    }

    @Test
    void calculateGameplayWeight_withNoPrerequisitesOrItems_shouldReturnZero() {
        ResearchDTO research = new ResearchDTO(
                1L, "BASIC", "Basic Research", 1, "Description",
                null, "", Set.of(), List.of(),
                0, List.of(), 0.0
        );
        List<ResearchDTO> allResearches = List.of(research);

        double weight = balancingService.calculateGameplayWeight(research, allResearches);

        // No items, no child researches = 0
        assertThat(weight).isEqualTo(0.0);
    }

    @Test
    void getResearchCountByTier_shouldGroupCorrectly() {
        ResearchDTO tier1Research = new ResearchDTO(1L, "R1", "R1", 1, "", null, "", Set.of(), List.of(), 0, List.of(), 0.0);
        ResearchDTO tier2Research1 = new ResearchDTO(2L, "R2", "R2", 2, "", null, "", Set.of(), List.of(), 0, List.of(), 0.0);
        ResearchDTO tier2Research2 = new ResearchDTO(3L, "R3", "R3", 2, "", null, "", Set.of(), List.of(), 0, List.of(), 0.0);
        ResearchDTO tier3Research = new ResearchDTO(4L, "R4", "R4", 3, "", null, "", Set.of(), List.of(), 0, List.of(), 0.0);

        when(researchService.findAll()).thenReturn(List.of(tier1Research, tier2Research1, tier2Research2, tier3Research));

        var result = balancingService.getResearchCountByTier();

        assertThat(result)
                .containsEntry(1, 1L)
                .containsEntry(2, 2L)
                .containsEntry(3, 1L);
    }

    @Test
    void getItemCountByType_shouldGroupCorrectly() {
        ItemDTO weapon1 = new ItemDTO(1L, "SWORD", "Sword", "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, "");
        ItemDTO weapon2 = new ItemDTO(2L, "AXE", "Axe", "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, "");
        ItemDTO building = new ItemDTO(3L, "HOUSE", "House", "Building", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, "");

        when(itemService.findAll()).thenReturn(List.of(weapon1, weapon2, building));

        var result = balancingService.getItemCountByType();

        assertThat(result)
                .containsEntry("Weapon", 2L)
                .containsEntry("Building", 1L);
    }

    @Test
    void findOverpoweredResearches_shouldReturnResearchesAboveThreshold() {
        ResearchDTO normalResearch = new ResearchDTO(
                1L, "NORMAL", "Normal", 1, "", null, "", Set.of(), List.of(), 0, List.of(), 0.0
        );
        // Research with 20 items = 60 weight (20 * 3)
        ResearchDTO overpoweredResearch = new ResearchDTO(
                2L, "OVERPOWERED", "Overpowered", 6, "", null, "", Set.of(), List.of(),
                20, List.of(), 0.0
        );

        when(researchService.findAll()).thenReturn(List.of(normalResearch, overpoweredResearch));

        var result = balancingService.findOverpoweredResearches(50.0);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().name()).isEqualTo("Overpowered");
    }

    @Test
    void analyzeBalance_shouldDetectIsolatedResearches() {
        ResearchDTO isolatedResearch = new ResearchDTO(
                1L, "ISOLATED", "Isolated", 1, "", null, "", Set.of(), List.of(), 0, List.of(), 0.0
        );

        when(researchService.findAll()).thenReturn(List.of(isolatedResearch));
        when(researchService.findIsolatedResearches()).thenReturn(List.of(isolatedResearch));
        when(itemService.findItemsWithoutResearch()).thenReturn(List.of());
        when(skillService.findAll()).thenReturn(List.of());
        when(characteristicService.findAll()).thenReturn(List.of());
        when(skillActionService.findAll()).thenReturn(List.of());

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(issue ->
                issue.type() == BalancingService.BalanceIssueType.ISOLATED_RESEARCH &&
                        issue.message().contains("Isolated"));
    }

    @Test
    void analyzeBalance_shouldDetectOrphanItems() {
        ItemDTO orphanItem = new ItemDTO(
                1L, "ORPHAN_SWORD", "Orphan Sword", "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, ""
        );

        when(researchService.findAll()).thenReturn(List.of());
        when(researchService.findIsolatedResearches()).thenReturn(List.of());
        when(itemService.findItemsWithoutResearch()).thenReturn(List.of(orphanItem));
        when(skillService.findAll()).thenReturn(List.of());
        when(characteristicService.findAll()).thenReturn(List.of());
        when(skillActionService.findAll()).thenReturn(List.of());

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(issue ->
                issue.type() == BalancingService.BalanceIssueType.ORPHAN_ITEM &&
                        issue.message().contains("Orphan Sword"));
    }

    @Test
    void getStatistics_shouldCalculateCorrectly() {
        ResearchDTO research1 = new ResearchDTO(1L, "R1", "R1", 1, "", null, "", Set.of(), List.of(), 2, List.of(), 0.0);
        ResearchDTO research2 = new ResearchDTO(2L, "R2", "R2", 2, "", null, "", Set.of(1L), List.of(), 3, List.of(), 0.0);
        ItemDTO item1 = new ItemDTO(1L, "ITEM1", "Item1", "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), 1L, "R1");
        ItemDTO item2 = new ItemDTO(2L, "ITEM2", "Item2", "Tool", 1, "", Set.of(), List.of(), Set.of(), List.of(), 1L, "R1");

        when(researchService.findAll()).thenReturn(List.of(research1, research2));
        when(itemService.findAll()).thenReturn(List.of(item1, item2));
        when(researchService.findIsolatedResearches()).thenReturn(List.of());
        when(itemService.findItemsWithoutResearch()).thenReturn(List.of());
        when(skillService.findAll()).thenReturn(List.of());
        when(characteristicService.findAll()).thenReturn(List.of());
        when(abilityService.findAll()).thenReturn(List.of());
        when(skillActionService.findAll()).thenReturn(List.of());

        var stats = balancingService.getStatistics();

        assertThat(stats.totalResearches()).isEqualTo(2);
        assertThat(stats.totalItems()).isEqualTo(2);
        assertThat(stats.averageItemsPerResearch()).isEqualTo(2.5); // (2+3)/2
        assertThat(stats.averagePrerequisites()).isEqualTo(0.5); // (0+1)/2
    }

    @Test
    void getStatistics_shouldIncludeNewEntityCounts() {
        when(researchService.findAll()).thenReturn(List.of());
        when(itemService.findAll()).thenReturn(List.of());
        when(researchService.findIsolatedResearches()).thenReturn(List.of());
        when(itemService.findItemsWithoutResearch()).thenReturn(List.of());
        when(skillService.findAll()).thenReturn(List.of(
                SkillDTO.builder().id(1L).name("S1").build(),
                SkillDTO.builder().id(2L).name("S2").build()
        ));
        when(characteristicService.findAll()).thenReturn(List.of(
                CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build()
        ));
        when(abilityService.findAll()).thenReturn(List.of(
                AbilityDTO.builder().id(1L).skillId(1L).name("A1").unlockLevel(10).build(),
                AbilityDTO.builder().id(2L).skillId(1L).name("A2").unlockLevel(20).build(),
                AbilityDTO.builder().id(3L).skillId(2L).name("A3").unlockLevel(10).build()
        ));
        when(skillActionService.findAll()).thenReturn(List.of(
                SkillActionDTO.builder().id(1L).skillId(1L).name("Act1").distributions(List.of()).build()
        ));

        var stats = balancingService.getStatistics();

        assertThat(stats.totalSkills()).isEqualTo(2);
        assertThat(stats.totalCharacteristics()).isEqualTo(1);
        assertThat(stats.totalAbilities()).isEqualTo(3);
        assertThat(stats.totalActions()).isEqualTo(1);
    }

    // --- Helper to stub all services for analyzeBalance ---

    private void stubAnalyzeBalanceDefaults() {
        when(researchService.findAll()).thenReturn(List.of());
        when(researchService.findIsolatedResearches()).thenReturn(List.of());
        when(itemService.findAll()).thenReturn(List.of());
        when(itemService.findItemsWithoutResearch()).thenReturn(List.of());
        when(skillService.findAll()).thenReturn(List.of());
        when(characteristicService.findAll()).thenReturn(List.of());
        when(abilityService.findAll()).thenReturn(List.of());
        when(skillActionService.findAll()).thenReturn(List.of());
    }

    // --- SKILL_NO_CHARACTERISTICS ---

    @Test
    void analyzeBalance_shouldDetectSkillWithoutCharacteristics() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT")
                .characteristicLinks(List.of()).abilityCount(1).build();
        when(skillService.findAll()).thenReturn(List.of(skill));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_NO_CHARACTERISTICS &&
                        i.message().contains("Combat"));
    }

    @Test
    void analyzeBalance_shouldDetectSkillWithNullCharacteristicLinks() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Magic").category("MAGIC")
                .characteristicLinks(null).abilityCount(1).build();
        when(skillService.findAll()).thenReturn(List.of(skill));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_NO_CHARACTERISTICS &&
                        i.message().contains("Magic"));
    }

    @Test
    void analyzeBalance_shouldNotFlagSkillWithCharacteristics() {
        stubAnalyzeBalanceDefaults();
        var link = SkillCharacteristicLinkDTO.builder().characteristicId(1L).characteristicCode("FOR").weight(100.0).build();
        var skill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT")
                .characteristicLinks(List.of(link)).abilityCount(1).build();
        when(skillService.findAll()).thenReturn(List.of(skill));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_NO_CHARACTERISTICS);
    }

    // --- SKILL_NO_CATEGORY ---

    @Test
    void analyzeBalance_shouldDetectSkillWithoutCategory() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").category(null)
                .characteristicLinks(List.of()).abilityCount(1).build();
        when(skillService.findAll()).thenReturn(List.of(skill));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_NO_CATEGORY &&
                        i.message().contains("Combat"));
    }

    @Test
    void analyzeBalance_shouldNotFlagSkillWithCategory() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT")
                .characteristicLinks(List.of()).abilityCount(1).build();
        when(skillService.findAll()).thenReturn(List.of(skill));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_NO_CATEGORY);
    }

    // --- SKILL_NO_ABILITIES ---

    @Test
    void analyzeBalance_shouldDetectSkillWithoutAbilities() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT")
                .characteristicLinks(List.of()).abilityCount(0).build();
        when(skillService.findAll()).thenReturn(List.of(skill));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_NO_ABILITIES &&
                        i.message().contains("Combat"));
    }

    @Test
    void analyzeBalance_shouldNotFlagSkillWithAbilities() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT")
                .characteristicLinks(List.of()).abilityCount(5).build();
        when(skillService.findAll()).thenReturn(List.of(skill));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_NO_ABILITIES);
    }

    // --- SKILL_NO_ACTIONS ---

    @Test
    void analyzeBalance_shouldDetectSkillWithoutActions() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").build();
        when(skillService.findAll()).thenReturn(List.of(skill));
        when(skillActionService.findAll()).thenReturn(List.of());

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_NO_ACTIONS &&
                        i.message().contains("Combat"));
    }

    @Test
    void analyzeBalance_shouldNotFlagSkillWithActions() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT")
                .characteristicLinks(List.of()).abilityCount(1).build();
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").distributions(List.of(
                        new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0)
                )).build();
        when(skillService.findAll()).thenReturn(List.of(skill));
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_NO_ACTIONS);
    }

    // --- UNUSED_CHARACTERISTIC ---

    @Test
    void analyzeBalance_shouldDetectUnusedCharacteristic() {
        stubAnalyzeBalanceDefaults();
        var characteristic = CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build();
        when(characteristicService.findAll()).thenReturn(List.of(characteristic));
        when(skillService.findAll()).thenReturn(List.of());

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.UNUSED_CHARACTERISTIC &&
                        i.message().contains("Force") && i.message().contains("FOR"));
    }

    @Test
    void analyzeBalance_shouldNotFlagUsedCharacteristic() {
        stubAnalyzeBalanceDefaults();
        var characteristic = CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build();
        var link = SkillCharacteristicLinkDTO.builder().characteristicId(1L).characteristicCode("FOR").weight(100.0).build();
        var skill = SkillDTO.builder().id(1L).name("Combat").characteristicLinks(List.of(link)).build();
        when(characteristicService.findAll()).thenReturn(List.of(characteristic));
        when(skillService.findAll()).thenReturn(List.of(skill));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.UNUSED_CHARACTERISTIC);
    }

    @Test
    void analyzeBalance_shouldDetectPartiallyUnusedCharacteristics() {
        stubAnalyzeBalanceDefaults();
        var c1 = CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build();
        var c2 = CharacteristicDTO.builder().id(2L).code("AGI").name("Agility").build();
        var link = SkillCharacteristicLinkDTO.builder().characteristicId(1L).characteristicCode("FOR").weight(100.0).build();
        var skill = SkillDTO.builder().id(1L).name("Combat").characteristicLinks(List.of(link)).build();
        when(characteristicService.findAll()).thenReturn(List.of(c1, c2));
        when(skillService.findAll()).thenReturn(List.of(skill));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.UNUSED_CHARACTERISTIC &&
                        i.message().contains("Agility"));
        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.UNUSED_CHARACTERISTIC &&
                        i.message().contains("Force"));
    }

    // --- ACTION_NO_DISTRIBUTION ---

    @Test
    void analyzeBalance_shouldDetectActionWithNoDistribution() {
        stubAnalyzeBalanceDefaults();
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").distributions(List.of()).build();
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_NO_DISTRIBUTION &&
                        i.message().contains("Slash"));
    }

    @Test
    void analyzeBalance_shouldDetectActionWithNullDistribution() {
        stubAnalyzeBalanceDefaults();
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").distributions(null).build();
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_NO_DISTRIBUTION &&
                        i.message().contains("Slash"));
    }

    // --- ACTION_DISTRIBUTION_INVALID ---

    @Test
    void analyzeBalance_shouldDetectInvalidDistributionTotal_under100() {
        stubAnalyzeBalanceDefaults();
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").distributions(List.of(
                        new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 60.0),
                        new ActionCharacteristicDistributionDTO(null, 2L, "AGI", 20.0)
                )).build();
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_DISTRIBUTION_INVALID &&
                        i.message().contains("Slash"));
    }

    @Test
    void analyzeBalance_shouldDetectInvalidDistributionTotal_over100() {
        stubAnalyzeBalanceDefaults();
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").distributions(List.of(
                        new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 70.0),
                        new ActionCharacteristicDistributionDTO(null, 2L, "AGI", 50.0)
                )).build();
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_DISTRIBUTION_INVALID &&
                        i.message().contains("Slash"));
    }

    @Test
    void analyzeBalance_shouldNotFlagValidDistribution() {
        stubAnalyzeBalanceDefaults();
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").distributions(List.of(
                        new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 60.0),
                        new ActionCharacteristicDistributionDTO(null, 2L, "AGI", 40.0)
                )).build();
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_DISTRIBUTION_INVALID);
        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_NO_DISTRIBUTION);
    }

    @Test
    void analyzeBalance_shouldHandleNullPercentageInDistribution() {
        stubAnalyzeBalanceDefaults();
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").distributions(List.of(
                        new ActionCharacteristicDistributionDTO(null, 1L, "FOR", null),
                        new ActionCharacteristicDistributionDTO(null, 2L, "AGI", 50.0)
                )).build();
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_DISTRIBUTION_INVALID);
    }

    @Test
    void analyzeBalance_shouldDetectItemNoMaterials() {
        stubAnalyzeBalanceDefaults();
        ItemDTO item = new ItemDTO(
                1L, "NOMAT", "NoMatItem", "Weapon", 1, "",
                Set.of(), List.of(), Set.of(), List.of(), null, ""
        );
        when(itemService.findAll()).thenReturn(List.of(item));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ITEM_NO_MATERIALS &&
                        i.message().contains("NoMatItem"));
    }

    @Test
    void analyzeBalance_shouldNotFlagItemWithMaterials() {
        stubAnalyzeBalanceDefaults();
        ItemDTO item = new ItemDTO(
                1L, "WITHMAT", "WithMatItem", "Weapon", 1, "",
                Set.of(1L, 2L), List.of(), Set.of(), List.of(), null, ""
        );
        when(itemService.findAll()).thenReturn(List.of(item));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i -> i.type() == BalancingService.BalanceIssueType.ITEM_NO_MATERIALS);
    }

    @Test
    void analyzeBalance_shouldHandleNullMaterialIds() {
        stubAnalyzeBalanceDefaults();
        ItemDTO item = new ItemDTO(
                1L, "NULLMAT", "NullMatItem", "Weapon", 1, "",
                null, List.of(), Set.of(), List.of(), null, ""
        );
        when(itemService.findAll()).thenReturn(List.of(item));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ITEM_NO_MATERIALS);
    }

    // --- calculateGameplayWeight single arg ---

    // --- getItemCountByTier ---

    @Test
    void getItemCountByTier_shouldGroupCorrectly() {
        ItemDTO tier1Item1 = new ItemDTO(1L, "ITEM1", "Item1", "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, "");
        ItemDTO tier1Item2 = new ItemDTO(2L, "ITEM2", "Item2", "Tool", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, "");
        ItemDTO tier3Item = new ItemDTO(3L, "ITEM3", "Item3", "Building", 3, "", Set.of(), List.of(), Set.of(), List.of(), null, "");

        when(itemService.findAll()).thenReturn(List.of(tier1Item1, tier1Item2, tier3Item));

        var result = balancingService.getItemCountByTier();

        assertThat(result)
                .containsEntry(1, 2L)
                .containsEntry(3, 1L);
    }

    // --- getWeightDistribution ---

    @Test
    void getWeightDistribution_shouldClassifyCorrectly() {
        ResearchDTO highWeight = new ResearchDTO(1L, "HIGH", "High", 1, "", null, "", Set.of(), List.of(), 20, List.of(), 0.0);
        ResearchDTO mediumWeight = new ResearchDTO(2L, "MEDIUM", "Medium", 1, "", null, "", Set.of(), List.of(), 5, List.of(), 0.0);
        ResearchDTO lowWeight = new ResearchDTO(3L, "LOW", "Low", 1, "", null, "", Set.of(), List.of(), 2, List.of(), 0.0);
        ResearchDTO noWeight = new ResearchDTO(4L, "NONE", "None", 1, "", null, "", Set.of(), List.of(), 0, List.of(), 0.0);

        when(researchService.findAll()).thenReturn(List.of(highWeight, mediumWeight, lowWeight, noWeight));

        var result = balancingService.getWeightDistribution();

        assertThat(result)
                .containsEntry("0", 1L)
                .containsEntry("1-10", 1L)
                .containsEntry("11-25", 1L)
                .containsEntry("50+", 1L);
    }

    // --- getSkillCountByCategory ---

    @Test
    void getSkillCountByCategory_shouldGroupCorrectly() {
        var skill1 = SkillDTO.builder().id(1L).name("Combat").category("COMBAT").build();
        var skill2 = SkillDTO.builder().id(2L).name("Magic").category("MAGIC").build();
        var skill3 = SkillDTO.builder().id(3L).name("Swords").category("COMBAT").build();
        var skillNoCategory = SkillDTO.builder().id(4L).name("Unknown").category(null).build();

        when(skillService.findAll()).thenReturn(List.of(skill1, skill2, skill3, skillNoCategory));

        var result = balancingService.getSkillCountByCategory();

        assertThat(result)
                .containsEntry("COMBAT", 2L)
                .containsEntry("MAGIC", 1L)
                .doesNotContainKey(null);
    }

    // --- getSkillCountPerCharacteristic ---

    @Test
    void getSkillCountPerCharacteristic_shouldCountCorrectly() {
        var link1 = SkillCharacteristicLinkDTO.builder().characteristicId(1L).characteristicCode("FOR").weight(50.0).build();
        var link2 = SkillCharacteristicLinkDTO.builder().characteristicId(2L).characteristicCode("AGI").weight(50.0).build();
        var skill1 = SkillDTO.builder().id(1L).name("Combat").characteristicLinks(List.of(link1, link2)).build();
        var skill2 = SkillDTO.builder().id(2L).name("Strength").characteristicLinks(List.of(link1)).build();

        when(skillService.findAll()).thenReturn(List.of(skill1, skill2));

        var result = balancingService.getSkillCountPerCharacteristic();

        assertThat(result)
                .containsEntry("FOR", 2L)
                .containsEntry("AGI", 1L);
    }

    // --- getAbilityCompletenessPerSkill ---

    @Test
    void getAbilityCompletenessPerSkill_shouldCalculateCorrectly() {
        var skill1 = SkillDTO.builder().id(1L).name("Combat").abilityCount(5).build();
        var skill2 = SkillDTO.builder().id(2L).name("Magic").abilityCount(10).build();
        var skill3 = SkillDTO.builder().id(3L).name("Crafting").abilityCount(0).build();

        when(skillService.findAll()).thenReturn(List.of(skill1, skill2, skill3));

        var result = balancingService.getAbilityCompletenessPerSkill();

        assertThat(result)
                .containsEntry("Combat", 50.0)
                .containsEntry("Magic", 100.0)
                .containsEntry("Crafting", 0.0);
    }

    // --- CHARACTERISTIC_OVERUSED ---

    @Test
    void analyzeBalance_shouldDetectCharacteristicOverused() {
        stubAnalyzeBalanceDefaults();
        var c1 = CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build();
        var c2 = CharacteristicDTO.builder().id(2L).code("AGI").name("Agility").build();

        var link1 = SkillCharacteristicLinkDTO.builder().characteristicId(1L).characteristicCode("FOR").weight(100.0).build();
        var skill1 = SkillDTO.builder().id(1L).name("S1").characteristicLinks(List.of(link1)).build();
        var skill2 = SkillDTO.builder().id(2L).name("S2").characteristicLinks(List.of(link1)).build();
        var skill3 = SkillDTO.builder().id(3L).name("S3").characteristicLinks(List.of(link1)).build();
        var skill4 = SkillDTO.builder().id(4L).name("S4").characteristicLinks(List.of(link1)).build();
        var skill5 = SkillDTO.builder().id(5L).name("S5").characteristicLinks(List.of(link1)).build();

        when(characteristicService.findAll()).thenReturn(List.of(c1, c2));
        when(skillService.findAll()).thenReturn(List.of(skill1, skill2, skill3, skill4, skill5));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.CHARACTERISTIC_OVERUSED &&
                        i.message().contains("Force") && i.message().contains("5/5"));
    }

    @Test
    void analyzeBalance_shouldNotFlagCharacteristicAtThreshold() {
        stubAnalyzeBalanceDefaults();
        var c1 = CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build();

        var link1 = SkillCharacteristicLinkDTO.builder().characteristicId(1L).characteristicCode("FOR").weight(100.0).build();
        var skill1 = SkillDTO.builder().id(1L).name("S1").characteristicLinks(List.of(link1)).build();
        var skill2 = SkillDTO.builder().id(2L).name("S2").characteristicLinks(List.of(link1)).build();
        var skill3 = SkillDTO.builder().id(3L).name("S3").characteristicLinks(List.of(link1)).build();
        var skill4 = SkillDTO.builder().id(4L).name("S4").characteristicLinks(List.of()).build();
        var skill5 = SkillDTO.builder().id(5L).name("S5").characteristicLinks(List.of()).build();

        when(characteristicService.findAll()).thenReturn(List.of(c1));
        when(skillService.findAll()).thenReturn(List.of(skill1, skill2, skill3, skill4, skill5));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i -> i.type() == BalancingService.BalanceIssueType.CHARACTERISTIC_OVERUSED);
    }

    // --- CHARACTERISTIC_UNDERUSED ---

    @Test
    void analyzeBalance_shouldDetectCharacteristicUnderused() {
        stubAnalyzeBalanceDefaults();
        // Need skills for all predefined categories to avoid CATEGORY_EMPTY issues
        var craftingSkill = SkillDTO.builder().id(3L).name("S3").category("CRAFTING").build();
        var explorationSkill = SkillDTO.builder().id(4L).name("S4").category("EXPLORATION").build();
        var infraSkill = SkillDTO.builder().id(5L).name("S5").category("INFRASTRUCTURE").build();
        var magicSkill = SkillDTO.builder().id(6L).name("S6").category("MAGIC").build();
        var researchSkill = SkillDTO.builder().id(7L).name("S7").category("RESEARCH").build();
        var socialSkill = SkillDTO.builder().id(8L).name("S8").category("SOCIAL").build();

        var c1 = CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build();
        var c2 = CharacteristicDTO.builder().id(2L).code("AGI").name("Agility").build();

        // FOR used in 2 skills, AGI used in only 1 skill -> AGI is underused
        var linkForS1 = SkillCharacteristicLinkDTO.builder().characteristicId(1L).characteristicCode("FOR").weight(100.0).build();
        var linkForAndAgi = SkillCharacteristicLinkDTO.builder().characteristicId(1L).characteristicCode("FOR").weight(50.0).build();
        var linkAgiOnly = SkillCharacteristicLinkDTO.builder().characteristicId(2L).characteristicCode("AGI").weight(50.0).build();

        var skill1 = SkillDTO.builder().id(1L).name("S1").category("COMBAT").characteristicLinks(List.of(linkForS1)).build();
        var skill2 = SkillDTO.builder().id(2L).name("S2").category("GATHERING").characteristicLinks(List.of(linkForAndAgi, linkAgiOnly)).build();

        when(characteristicService.findAll()).thenReturn(List.of(c1, c2));
        when(skillService.findAll()).thenReturn(List.of(skill1, skill2, craftingSkill, explorationSkill, infraSkill, magicSkill, researchSkill, socialSkill));

        var issues = balancingService.analyzeBalance();

        // Agility is used in only 1 skill -> underused
        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.CHARACTERISTIC_UNDERUSED &&
                        i.message().contains("Agility"));
    }

    @Test
    void analyzeBalance_shouldNotFlagCharacteristicWithMultipleUses() {
        stubAnalyzeBalanceDefaults();
        var c1 = CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build();

        var link1 = SkillCharacteristicLinkDTO.builder().characteristicId(1L).characteristicCode("FOR").weight(100.0).build();
        var skill1 = SkillDTO.builder().id(1L).name("S1").characteristicLinks(List.of(link1)).build();
        var skill2 = SkillDTO.builder().id(2L).name("S2").characteristicLinks(List.of(link1)).build();

        when(characteristicService.findAll()).thenReturn(List.of(c1));
        when(skillService.findAll()).thenReturn(List.of(skill1, skill2));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i -> i.type() == BalancingService.BalanceIssueType.CHARACTERISTIC_UNDERUSED);
    }

    // --- ACTION_NO_XP ---

    @Test
    void analyzeBalance_shouldDetectActionNoXp() {
        stubAnalyzeBalanceDefaults();
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("WeakAttack").baseXp(0.0).distributions(List.of()).build();
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_NO_XP &&
                        i.message().contains("WeakAttack"));
    }

    @Test
    void analyzeBalance_shouldDetectActionNullXp() {
        stubAnalyzeBalanceDefaults();
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("NoXpAction").baseXp(null).distributions(List.of()).build();
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_NO_XP);
    }

    @Test
    void analyzeBalance_shouldNotFlagActionWithXp() {
        stubAnalyzeBalanceDefaults();
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("StrongAttack").baseXp(100.0).distributions(List.of()).build();
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i -> i.type() == BalancingService.BalanceIssueType.ACTION_NO_XP);
    }

    // --- ACTION_DISTRIBUTION_UNLINKED_CHAR ---

    @Test
    void analyzeBalance_shouldDetectDistributionUnlinkedChar() {
        stubAnalyzeBalanceDefaults();
        var link = SkillCharacteristicLinkDTO.builder().characteristicId(1L).characteristicCode("FOR").weight(100.0).build();
        var skill = SkillDTO.builder().id(1L).name("Combat").characteristicLinks(List.of(link)).build();

        var dist = new ActionCharacteristicDistributionDTO(null, 2L, "AGI", 100.0);
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").distributions(List.of(dist)).build();

        when(skillService.findAll()).thenReturn(List.of(skill));
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_DISTRIBUTION_UNLINKED_CHAR &&
                        i.message().contains("AGI"));
    }

    @Test
    void analyzeBalance_shouldNotFlagDistributionToLinkedChar() {
        stubAnalyzeBalanceDefaults();
        var link = SkillCharacteristicLinkDTO.builder().characteristicId(1L).characteristicCode("FOR").weight(100.0).build();
        var skill = SkillDTO.builder().id(1L).name("Combat").characteristicLinks(List.of(link)).build();

        var dist = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").distributions(List.of(dist)).build();

        when(skillService.findAll()).thenReturn(List.of(skill));
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_DISTRIBUTION_UNLINKED_CHAR);
    }

    // --- SKILL_XP_IMBALANCE ---

    @Test
    void analyzeBalance_shouldDetectSkillXpImbalance() {
        stubAnalyzeBalanceDefaults();
        // Need skills for all predefined categories to avoid CATEGORY_EMPTY issues
        var combatSkill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT").build();
        var gatheringSkill = SkillDTO.builder().id(2L).name("Gathering").category("GATHERING").build();
        var craftingSkill = SkillDTO.builder().id(3L).name("Crafting").category("CRAFTING").build();
        var explorationSkill = SkillDTO.builder().id(4L).name("Exploration").category("EXPLORATION").build();
        var infraSkill = SkillDTO.builder().id(5L).name("Infrastructure").category("INFRASTRUCTURE").build();
        var magicSkill = SkillDTO.builder().id(6L).name("Magic").category("MAGIC").build();
        var researchSkill = SkillDTO.builder().id(7L).name("Research").category("RESEARCH").build();
        var socialSkill = SkillDTO.builder().id(8L).name("Social").category("SOCIAL").build();

        // Same frequency so effective rate ratio = baseXp ratio
        // Need ratio > 10.0 to trigger: 110/10 = 11x > 10.0 threshold
        var action1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Weak").baseXp(10.0).usageFrequency(3).distributions(List.of()).build();
        var action2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("Strong").baseXp(110.0).usageFrequency(3).distributions(List.of()).build();

        when(skillService.findAll()).thenReturn(List.of(combatSkill, gatheringSkill, craftingSkill, explorationSkill, infraSkill, magicSkill, researchSkill, socialSkill));
        when(skillActionService.findAll()).thenReturn(List.of(action1, action2));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_XP_IMBALANCE &&
                        i.message().contains("Combat") &&
                        i.message().contains("ratio:"));
    }

    @Test
    void analyzeBalance_shouldNotFlagSkillXpWithinRatio() {
        stubAnalyzeBalanceDefaults();
        var combatSkill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT").build();
        var gatheringSkill = SkillDTO.builder().id(2L).name("Gathering").category("GATHERING").build();
        var craftingSkill = SkillDTO.builder().id(3L).name("Crafting").category("CRAFTING").build();
        var explorationSkill = SkillDTO.builder().id(4L).name("Exploration").category("EXPLORATION").build();
        var infraSkill = SkillDTO.builder().id(5L).name("Infrastructure").category("INFRASTRUCTURE").build();
        var magicSkill = SkillDTO.builder().id(6L).name("Magic").category("MAGIC").build();
        var researchSkill = SkillDTO.builder().id(7L).name("Research").category("RESEARCH").build();
        var socialSkill = SkillDTO.builder().id(8L).name("Social").category("SOCIAL").build();

        // Same frequency, ratio = 50/10 = 5.0 which is NOT > 5.0 so no flag
        var action1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Weak").baseXp(10.0).usageFrequency(3).distributions(List.of()).build();
        var action2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("Strong").baseXp(50.0).usageFrequency(3).distributions(List.of()).build();

        when(skillService.findAll()).thenReturn(List.of(combatSkill, gatheringSkill, craftingSkill, explorationSkill, infraSkill, magicSkill, researchSkill, socialSkill));
        when(skillActionService.findAll()).thenReturn(List.of(action1, action2));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_XP_IMBALANCE);
    }

    @Test
    void analyzeBalance_shouldIgnoreZeroXpForImbalance() {
        stubAnalyzeBalanceDefaults();
        var combatSkill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT").build();
        var gatheringSkill = SkillDTO.builder().id(2L).name("Gathering").category("GATHERING").build();
        var craftingSkill = SkillDTO.builder().id(3L).name("Crafting").category("CRAFTING").build();
        var explorationSkill = SkillDTO.builder().id(4L).name("Exploration").category("EXPLORATION").build();
        var infraSkill = SkillDTO.builder().id(5L).name("Infrastructure").category("INFRASTRUCTURE").build();
        var magicSkill = SkillDTO.builder().id(6L).name("Magic").category("MAGIC").build();
        var researchSkill = SkillDTO.builder().id(7L).name("Research").category("RESEARCH").build();
        var socialSkill = SkillDTO.builder().id(8L).name("Social").category("SOCIAL").build();

        // Zero XP action filtered out (baseXp > 0 required), only one action left => no imbalance
        var action1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Zero").baseXp(0.0).usageFrequency(3).distributions(List.of()).build();
        var action2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("Normal").baseXp(50.0).usageFrequency(3).distributions(List.of()).build();

        when(skillService.findAll()).thenReturn(List.of(combatSkill, gatheringSkill, craftingSkill, explorationSkill, infraSkill, magicSkill, researchSkill, socialSkill));
        when(skillActionService.findAll()).thenReturn(List.of(action1, action2));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_XP_IMBALANCE);
    }

    // --- CATEGORY_IMBALANCED ---

    @Test
    void analyzeBalance_shouldDetectCategoryImbalanced() {
        stubAnalyzeBalanceDefaults();
        var skill1 = SkillDTO.builder().id(1L).name("S1").category("COMBAT").build();
        var skill2 = SkillDTO.builder().id(2L).name("S2").category("COMBAT").build();
        var skill3 = SkillDTO.builder().id(3L).name("S3").category("COMBAT").build();
        var skill4 = SkillDTO.builder().id(4L).name("S4").category("COMBAT").build();
        var skill5 = SkillDTO.builder().id(5L).name("S5").category("COMBAT").build();
        var skill6 = SkillDTO.builder().id(6L).name("S6").category("MAGIC").build();

        when(skillService.findAll()).thenReturn(List.of(skill1, skill2, skill3, skill4, skill5, skill6));

        var issues = balancingService.analyzeBalance();

        // With 6 skills, avg=3. MAGIC has 1 skill (ratio 3.0 > 2.0 threshold)
        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.CATEGORY_IMBALANCED &&
                        i.message().contains("MAGIC") && i.message().contains("1"));
    }

    @Test
    void analyzeBalance_shouldNotFlagBalancedCategories() {
        stubAnalyzeBalanceDefaults();
        var skill1 = SkillDTO.builder().id(1L).name("S1").category("COMBAT").build();
        var skill2 = SkillDTO.builder().id(2L).name("S2").category("COMBAT").build();
        var skill3 = SkillDTO.builder().id(3L).name("S3").category("MAGIC").build();
        var skill4 = SkillDTO.builder().id(4L).name("S4").category("MAGIC").build();

        when(skillService.findAll()).thenReturn(List.of(skill1, skill2, skill3, skill4));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i -> i.type() == BalancingService.BalanceIssueType.CATEGORY_IMBALANCED);
    }

    // --- RESEARCH_NO_SKILL ---

    @Test
    void analyzeBalance_shouldDetectResearchNoSkill() {
        stubAnalyzeBalanceDefaults();
        ResearchDTO research = new ResearchDTO(
                1L, "NO_SKILL", "NoSkillResearch", 1, "",
                null, "", Set.of(), List.of(), 0, List.of(), 0.0
        );
        when(researchService.findAll()).thenReturn(List.of(research));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.RESEARCH_NO_SKILL &&
                        i.message().contains("NoSkillResearch"));
    }

    @Test
    void analyzeBalance_shouldNotFlagResearchWithSkill() {
        stubAnalyzeBalanceDefaults();
        ResearchDTO research = new ResearchDTO(
                1L, "WITH_SKILL", "WithSkillResearch", 1, "",
                1L, "Combat", Set.of(), List.of(), 0, List.of(), 0.0
        );
        when(researchService.findAll()).thenReturn(List.of(research));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i -> i.type() == BalancingService.BalanceIssueType.RESEARCH_NO_SKILL);
    }

    // --- calculateGameplayWeight single arg ---

    @Test
    void calculateGameplayWeight_singleArg_shouldUseItemsOnly() {
        ResearchDTO research = new ResearchDTO(
                1L, "TEST", "Test", 1, "",
                null, "", Set.of(), List.of(),
                5, List.of(), 0.0
        );

        double weight = balancingService.calculateGameplayWeight(research);

        assertThat(weight).isEqualTo(15.0); // 5 * 3
    }

    @Test
    void calculateGameplayWeight_singleArg_shouldReturnZeroWithNoItems() {
        ResearchDTO research = new ResearchDTO(
                1L, "EMPTY", "Empty", 1, "",
                null, "", Set.of(), List.of(),
                0, List.of(), 0.0
        );

        double weight = balancingService.calculateGameplayWeight(research);

        assertThat(weight).isEqualTo(0.0);
    }

    // --- ACTION_XP_RATE_TOO_HIGH ---

    @Test
    void analyzeBalance_shouldDetectActionXpRateTooHigh() {
        stubAnalyzeBalanceDefaults();
        // 5 low actions: 10 XP * freq 1 → rate = 10*30 = 300 each
        // 1 OP action: 1000 XP * freq 5 → rate = 1000*720 = 720000
        // avg = (300*5 + 720000)/6 = 120250. OP ratio = 720000/120250 ≈ 5.99 > 3.5 → flagged
        var action1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Weak1").baseXp(10.0).usageFrequency(1).distributions(List.of()).build();
        var action2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("Weak2").baseXp(10.0).usageFrequency(1).distributions(List.of()).build();
        var action3 = SkillActionDTO.builder().id(3L).skillId(1L).skillName("Combat")
                .name("Weak3").baseXp(10.0).usageFrequency(1).distributions(List.of()).build();
        var action4 = SkillActionDTO.builder().id(4L).skillId(1L).skillName("Combat")
                .name("Weak4").baseXp(10.0).usageFrequency(1).distributions(List.of()).build();
        var action5 = SkillActionDTO.builder().id(5L).skillId(1L).skillName("Combat")
                .name("Weak5").baseXp(10.0).usageFrequency(1).distributions(List.of()).build();
        var action6 = SkillActionDTO.builder().id(6L).skillId(1L).skillName("Combat")
                .name("OP").baseXp(1000.0).usageFrequency(5).distributions(List.of()).build();

        when(skillActionService.findAll()).thenReturn(List.of(action1, action2, action3, action4, action5, action6));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_XP_RATE_TOO_HIGH &&
                        i.message().contains("OP"));
    }

    @Test
    void analyzeBalance_shouldDetectActionXpRateTooLow() {
        stubAnalyzeBalanceDefaults();
        // Action1: 100 XP * freq 5 = rate 500
        // Action2: 100 XP * freq 5 = rate 500
        // Action3: 1 XP * freq 1 = rate 1 => way below avg
        var action1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Strong1").baseXp(100.0).usageFrequency(5).distributions(List.of()).build();
        var action2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("Strong2").baseXp(100.0).usageFrequency(5).distributions(List.of()).build();
        var action3 = SkillActionDTO.builder().id(3L).skillId(1L).skillName("Combat")
                .name("Useless").baseXp(1.0).usageFrequency(1).distributions(List.of()).build();

        when(skillActionService.findAll()).thenReturn(List.of(action1, action2, action3));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_XP_RATE_TOO_LOW &&
                        i.message().contains("Useless"));
    }

    @Test
    void analyzeBalance_shouldNotFlagBalancedActionXpRates() {
        stubAnalyzeBalanceDefaults();
        // All similar effective rates
        var action1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("A1").baseXp(10.0).usageFrequency(3).distributions(List.of()).build();
        var action2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("A2").baseXp(15.0).usageFrequency(2).distributions(List.of()).build();
        var action3 = SkillActionDTO.builder().id(3L).skillId(1L).skillName("Combat")
                .name("A3").baseXp(20.0).usageFrequency(2).distributions(List.of()).build();

        when(skillActionService.findAll()).thenReturn(List.of(action1, action2, action3));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_XP_RATE_TOO_HIGH);
        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_XP_RATE_TOO_LOW);
    }

    @Test
    void analyzeBalance_shouldSkipUsageXpCheckWithSingleAction() {
        stubAnalyzeBalanceDefaults();
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Only").baseXp(100.0).usageFrequency(5).distributions(List.of()).build();

        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_XP_RATE_TOO_HIGH);
        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_XP_RATE_TOO_LOW);
    }

    @Test
    void analyzeBalance_shouldSkipUsageXpCheckWithNullUsageFrequency() {
        stubAnalyzeBalanceDefaults();
        var action1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("A1").baseXp(10.0).usageFrequency(null).distributions(List.of()).build();
        var action2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("A2").baseXp(100.0).usageFrequency(null).distributions(List.of()).build();

        when(skillActionService.findAll()).thenReturn(List.of(action1, action2));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_XP_RATE_TOO_HIGH);
        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_XP_RATE_TOO_LOW);
    }

    // --- getAvgSkillXpPerSkill ---

    @Test
    void getAvgSkillXpPerSkill_shouldReturnFrequencyWeightedXp() {
        // Both actions freq 3 → 180 actions/h
        var action1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").baseXp(100.0).usageFrequency(3).build();
        var action2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("Stab").baseXp(200.0).usageFrequency(3).build();

        when(skillActionService.findAll()).thenReturn(List.of(action1, action2));

        var result = balancingService.getAvgSkillXpPerSkill();

        // Weighted avg: (3*12600 + 3*25200) / (3+3) = 18900 (same as simple avg when same freq)
        assertThat(result).containsEntry("Combat", 18900.0);
    }

    @Test
    void getAvgSkillXpPerSkill_shouldGroupBySkill() {
        var action1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").baseXp(100.0).usageFrequency(3).build();
        var action2 = SkillActionDTO.builder().id(2L).skillId(2L).skillName("Mining")
                .name("Mine").baseXp(50.0).usageFrequency(3).build();

        when(skillActionService.findAll()).thenReturn(List.of(action1, action2));

        var result = balancingService.getAvgSkillXpPerSkill();

        // freq 3 → 180 actions/h
        assertThat(result).containsEntry("Combat", 12600.0);  // 100 * 0.7 * 180
        assertThat(result).containsEntry("Mining", 6300.0);   // 50 * 0.7 * 180
    }

    // --- getActionCountPerCharacteristic ---

    @Test
    void getActionCountPerCharacteristic_shouldCountActions() {
        var dist1 = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 60.0);
        var dist2 = new ActionCharacteristicDistributionDTO(null, 2L, "AGI", 40.0);
        var action1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").distributions(List.of(dist1, dist2)).build();
        var dist3 = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
        var action2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("Stab").distributions(List.of(dist3)).build();

        when(skillActionService.findAll()).thenReturn(List.of(action1, action2));

        var result = balancingService.getActionCountPerCharacteristic();

        assertThat(result).containsEntry("FOR", 2L);
        assertThat(result).containsEntry("AGI", 1L);
    }

    @Test
    void getActionCountPerCharacteristic_shouldSkipNullDistributions() {
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").distributions(null).build();

        when(skillActionService.findAll()).thenReturn(List.of(action));

        var result = balancingService.getActionCountPerCharacteristic();

        assertThat(result).isEmpty();
    }

    // --- getAvgCharacteristicXpPerCharacteristic ---

    @Test
    void getAvgCharacteristicXpPerCharacteristic_shouldCalculateFrequencyWeightedXp() {
        var dist = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").baseXp(100.0).usageFrequency(3).distributions(List.of(dist)).build();

        when(skillActionService.findAll()).thenReturn(List.of(action));

        var result = balancingService.getAvgCharacteristicXpPerCharacteristic();

        // 100 * 0.30 * (100/100) * 180 (freq 3) = 5400
        assertThat(result.get("FOR")).isEqualTo(5400.0);
    }

    @Test
    void getAvgCharacteristicXpPerCharacteristic_shouldSplitBetweenCharacteristics() {
        var dist1 = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 60.0);
        var dist2 = new ActionCharacteristicDistributionDTO(null, 2L, "AGI", 40.0);
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").baseXp(100.0).usageFrequency(3).distributions(List.of(dist1, dist2)).build();

        when(skillActionService.findAll()).thenReturn(List.of(action));

        var result = balancingService.getAvgCharacteristicXpPerCharacteristic();

        // FOR: 100 * 0.30 * 0.60 * 180 = 3240.0
        // AGI: 100 * 0.30 * 0.40 * 180 = 2160.0
        assertThat(result.get("FOR")).isEqualTo(3240.0);
        assertThat(result.get("AGI")).isEqualTo(2160.0);
    }

    @Test
    void getAvgCharacteristicXpPerCharacteristic_shouldAverageAcrossActions() {
        var dist1 = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
        var action1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").baseXp(100.0).usageFrequency(3).distributions(List.of(dist1)).build();
        var dist2 = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
        var action2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("Stab").baseXp(200.0).usageFrequency(3).distributions(List.of(dist2)).build();

        when(skillActionService.findAll()).thenReturn(List.of(action1, action2));

        var result = balancingService.getAvgCharacteristicXpPerCharacteristic();

        // Weighted avg: action1 standalone=5400 (freq 3), action2 standalone=10800 (freq 3)
        // (3*5400 + 3*10800) / (3+3) = 8100 (same as simple avg when same freq)
        assertThat(result.get("FOR")).isEqualTo(8100.0);
    }

    @Test
    void getAvgCharacteristicXpPerCharacteristic_shouldHandleNullBaseXp() {
        var dist = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").baseXp(null).usageFrequency(3).distributions(List.of(dist)).build();

        when(skillActionService.findAll()).thenReturn(List.of(action));

        var result = balancingService.getAvgCharacteristicXpPerCharacteristic();

        assertThat(result).isEmpty();
    }

    // --- SKILL_TOO_FEW_ACTIONS ---

    @Test
    void analyzeBalance_shouldDetectSkillTooFewActions() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT").build();
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").baseXp(10.0).usageFrequency(3).distributions(List.of()).build();

        when(skillService.findAll()).thenReturn(List.of(skill));
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_TOO_FEW_ACTIONS &&
                        i.message().contains("Combat") && i.message().contains("1 action"));
    }

    @Test
    void analyzeBalance_shouldNotFlagSkillWithEnoughActions() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT").build();
        var a1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").baseXp(10.0).usageFrequency(3).distributions(List.of()).build();
        var a2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("Stab").baseXp(10.0).usageFrequency(3).distributions(List.of()).build();
        var a3 = SkillActionDTO.builder().id(3L).skillId(1L).skillName("Combat")
                .name("Parry").baseXp(10.0).usageFrequency(3).distributions(List.of()).build();

        when(skillService.findAll()).thenReturn(List.of(skill));
        when(skillActionService.findAll()).thenReturn(List.of(a1, a2, a3));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_TOO_FEW_ACTIONS);
    }

    @Test
    void analyzeBalance_shouldNotFlagSkillWithZeroActions_asTooFew() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT").build();

        when(skillService.findAll()).thenReturn(List.of(skill));
        when(skillActionService.findAll()).thenReturn(List.of());

        var issues = balancingService.analyzeBalance();

        // SKILL_NO_ACTIONS handles that case, not SKILL_TOO_FEW_ACTIONS
        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_TOO_FEW_ACTIONS);
    }

    // --- SKILL_XP_PROGRESSION_FAST / SLOW ---

    @Test
    void analyzeBalance_shouldDetectSkillXpProgressionTooFast() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT").build();
        // Weighted average model: all same freq → avg = standalone rate
        // With base=500, mod=2 (avgTierXp=5250), freq=5 → 720 actions/h
        // weightedAvg = 5250*0.7*720 = 2,646,000/hour (same for all 3)
        // hours = 290,000 / 2,646,000 ≈ 0.11h < 40h => FAST
        var a1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("A1").baseXp(500.0).tierModifier(2.0).usageFrequency(5).distributions(List.of()).build();
        var a2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("A2").baseXp(500.0).tierModifier(2.0).usageFrequency(5).distributions(List.of()).build();
        var a3 = SkillActionDTO.builder().id(3L).skillId(1L).skillName("Combat")
                .name("A3").baseXp(500.0).tierModifier(2.0).usageFrequency(5).distributions(List.of()).build();

        when(skillService.findAll()).thenReturn(List.of(skill));
        when(skillActionService.findAll()).thenReturn(List.of(a1, a2, a3));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_XP_PROGRESSION_FAST &&
                        i.message().contains("Combat"));
    }

    @Test
    void analyzeBalance_shouldDetectSkillXpProgressionTooSlow() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT").build();
        // Need hours > 80 to trigger SLOW
        // With base=0.5, mod=1 (avgTierXp=0.5), freq=1 → 30 actions/h
        // weightedAvg = 0.5*0.7*30 = 10.5/hour
        // hours = 290,000 / 10.5 ≈ 27619h > 80h => SLOW
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Weak").baseXp(0.5).tierModifier(1.0).usageFrequency(1).distributions(List.of()).build();

        when(skillService.findAll()).thenReturn(List.of(skill));
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_XP_PROGRESSION_SLOW &&
                        i.message().contains("Combat"));
    }

    @Test
    void analyzeBalance_shouldNotFlagBalancedXpProgression() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT").build();
        // Target 40-80h with weighted average
        // With base=30, mod=1 (avgTierXp=30), freq=3 → 180 actions/h
        // weightedAvg = 30*0.7*180 = 3780/hour (same for all, so avg = standalone)
        // hours = 290000 / 3780 ≈ 76.7h — within 40-80h range
        var a1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("A1").baseXp(30.0).tierModifier(1.0).usageFrequency(3).distributions(List.of()).build();
        var a2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("A2").baseXp(30.0).tierModifier(1.0).usageFrequency(3).distributions(List.of()).build();
        var a3 = SkillActionDTO.builder().id(3L).skillId(1L).skillName("Combat")
                .name("A3").baseXp(30.0).tierModifier(1.0).usageFrequency(3).distributions(List.of()).build();

        when(skillService.findAll()).thenReturn(List.of(skill));
        when(skillActionService.findAll()).thenReturn(List.of(a1, a2, a3));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_XP_PROGRESSION_FAST);
        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_XP_PROGRESSION_SLOW);
    }

    @Test
    void analyzeBalance_shouldSkipXpProgressionWithNullUsageFrequency() {
        stubAnalyzeBalanceDefaults();
        var skill = SkillDTO.builder().id(1L).name("Combat").category("COMBAT").build();
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").baseXp(10.0).usageFrequency(null).distributions(List.of()).build();

        when(skillService.findAll()).thenReturn(List.of(skill));
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_XP_PROGRESSION_FAST);
        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.SKILL_XP_PROGRESSION_SLOW);
    }

    // --- CHARACTERISTIC_TOO_FEW_ACTIONS ---

    @Test
    void analyzeBalance_shouldDetectCharacteristicTooFewActions() {
        stubAnalyzeBalanceDefaults();
        var c = CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build();
        var dist = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").baseXp(10.0).usageFrequency(3).distributions(List.of(dist)).build();

        when(characteristicService.findAll()).thenReturn(List.of(c));
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.CHARACTERISTIC_TOO_FEW_ACTIONS &&
                        i.message().contains("FOR") && i.message().contains("1 action"));
    }

    @Test
    void analyzeBalance_shouldNotFlagCharacteristicWithEnoughActions() {
        stubAnalyzeBalanceDefaults();
        var c = CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build();
        var dist1 = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
        var dist2 = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
        var dist3 = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
        var a1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("A1").distributions(List.of(dist1)).build();
        var a2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("A2").distributions(List.of(dist2)).build();
        var a3 = SkillActionDTO.builder().id(3L).skillId(1L).skillName("Combat")
                .name("A3").distributions(List.of(dist3)).build();

        when(characteristicService.findAll()).thenReturn(List.of(c));
        when(skillActionService.findAll()).thenReturn(List.of(a1, a2, a3));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.CHARACTERISTIC_TOO_FEW_ACTIONS);
    }

    // --- CHARACTERISTIC_XP_PROGRESSION_FAST / SLOW ---

        @Test
        void analyzeBalance_shouldDetectCharacteristicXpProgressionTooFast() {
            stubAnalyzeBalanceDefaults();
            var c = CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build();
            // Need hours < 120 to trigger FAST for characteristics (900k XP)
            // With base=500, mod=2 (avgTierXp=5250), 30% * 100% dist, freq=5 → 720 actions/h
            // weightedAvg = 5250*0.30*1.0*720 = 1,134,000/hour (same for all 3)
            // hours = 900,000 / 1,134,000 ≈ 0.79h < 120h => FAST
            var dist = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
            var a1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                    .name("A1").baseXp(500.0).tierModifier(2.0).usageFrequency(5).distributions(List.of(dist)).build();
            var a2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                    .name("A2").baseXp(500.0).tierModifier(2.0).usageFrequency(5).distributions(List.of(dist)).build();
            var a3 = SkillActionDTO.builder().id(3L).skillId(1L).skillName("Combat")
                    .name("A3").baseXp(500.0).tierModifier(2.0).usageFrequency(5).distributions(List.of(dist)).build();

            when(characteristicService.findAll()).thenReturn(List.of(c));
            when(skillActionService.findAll()).thenReturn(List.of(a1, a2, a3));

            var issues = balancingService.analyzeBalance();

            assertThat(issues).anyMatch(i ->
                    i.type() == BalancingService.BalanceIssueType.CHARACTERISTIC_XP_PROGRESSION_FAST &&
                            i.message().contains("Force"));
        }

        @Test
        void analyzeBalance_shouldDetectCharacteristicXpProgressionTooSlow() {
            stubAnalyzeBalanceDefaults();
            var c = CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build();
            // Need hours > 160 to trigger SLOW (900k XP)
            // With base=0.5, mod=1, 30% * 100% dist, freq=1 → 30 actions/h
            // weightedAvg = 0.5*0.30*1.0*30 = 4.5/hour
            // hours = 900000 / 4.5 = 200000h > 160h => SLOW
            var dist = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
            var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                    .name("Weak").baseXp(0.5).tierModifier(1.0).usageFrequency(1).distributions(List.of(dist)).build();

            when(characteristicService.findAll()).thenReturn(List.of(c));
            when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.CHARACTERISTIC_XP_PROGRESSION_SLOW &&
                        i.message().contains("Force"));
    }

    @Test
    void analyzeBalance_shouldNotFlagBalancedCharacteristicXpProgression() {
        stubAnalyzeBalanceDefaults();
        var c = CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build();
        // Target 120-160h for characteristics (900k XP), weighted average
        // With base=28, mod=1, 100% dist, freq=5 → 720 actions/h
        // weightedAvg = 28*0.3*1.0*720 = 6048/hour (same for all 3)
        // hours = 900000 / 6048 ≈ 148.8h — within 120-160h
        var dist = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
        var a1 = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("A1").baseXp(28.0).tierModifier(1.0).usageFrequency(5).distributions(List.of(dist)).build();
        var a2 = SkillActionDTO.builder().id(2L).skillId(1L).skillName("Combat")
                .name("A2").baseXp(28.0).tierModifier(1.0).usageFrequency(5).distributions(List.of(dist)).build();
        var a3 = SkillActionDTO.builder().id(3L).skillId(1L).skillName("Combat")
                .name("A3").baseXp(28.0).tierModifier(1.0).usageFrequency(5).distributions(List.of(dist)).build();

        when(characteristicService.findAll()).thenReturn(List.of(c));
        when(skillActionService.findAll()).thenReturn(List.of(a1, a2, a3));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.CHARACTERISTIC_XP_PROGRESSION_FAST);
        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.CHARACTERISTIC_XP_PROGRESSION_SLOW);
    }

    @Test
    void analyzeBalance_shouldSkipCharacteristicXpProgressionWithNullFrequency() {
        stubAnalyzeBalanceDefaults();
        var c = CharacteristicDTO.builder().id(1L).code("FOR").name("Force").build();
        var dist = new ActionCharacteristicDistributionDTO(null, 1L, "FOR", 100.0);
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Slash").baseXp(10.0).usageFrequency(null).distributions(List.of(dist)).build();

        when(characteristicService.findAll()).thenReturn(List.of(c));
        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.CHARACTERISTIC_XP_PROGRESSION_FAST);
        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.CHARACTERISTIC_XP_PROGRESSION_SLOW);
    }

    // --- weightedAverageXpRate ---

    @Test
    void weightedAverageXpRate_shouldReturnZeroForEmptyList() {
        assertThat(BalancingService.weightedAverageXpRate(List.of())).isEqualTo(0.0);
    }

    @Test
    void weightedAverageXpRate_withSingleEntry_shouldReturnRate() {
        // Single entry: rate=1000, freq=3 → weighted avg = 1000
        var pairs = List.of(new double[]{1000.0, 3.0});
        assertThat(BalancingService.weightedAverageXpRate(pairs)).isEqualTo(1000.0);
    }

    @Test
    void weightedAverageXpRate_withSameFreq_shouldReturnSimpleAverage() {
        // Same freq: (3*100 + 3*200) / (3+3) = 150
        var pairs = List.of(new double[]{100.0, 3.0}, new double[]{200.0, 3.0});
        assertThat(BalancingService.weightedAverageXpRate(pairs)).isEqualTo(150.0);
    }

    @Test
    void weightedAverageXpRate_withDifferentFreqs_shouldWeightByFrequency() {
        // freq=5 action dominates: (5*500 + 1*100) / (5+1) = 2600/6 ≈ 433.33
        var pairs = List.of(new double[]{500.0, 5.0}, new double[]{100.0, 1.0});
        assertThat(BalancingService.weightedAverageXpRate(pairs)).isCloseTo(433.33, within(0.01));
    }

    @Test
    void weightedAverageXpRate_shouldNotInflateWithMoreActions() {
        // Core property: adding identical actions should NOT change the average
        var onePair = List.of(new double[]{1000.0, 3.0});
        var threePairs = List.of(
                new double[]{1000.0, 3.0},
                new double[]{1000.0, 3.0},
                new double[]{1000.0, 3.0});
        assertThat(BalancingService.weightedAverageXpRate(onePair))
                .isEqualTo(BalancingService.weightedAverageXpRate(threePairs));
    }

    // --- avgXpAcrossTiers ---

    @Test
    void avgXpAcrossTiers_withModifier1_shouldReturnBaseXp() {
        assertThat(BalancingService.avgXpAcrossTiers(100.0, 1.0)).isEqualTo(100.0);
    }

    @Test
    void avgXpAcrossTiers_withNullModifier_shouldReturnBaseXp() {
        assertThat(BalancingService.avgXpAcrossTiers(100.0, null)).isEqualTo(100.0);
    }

    @Test
    void avgXpAcrossTiers_withModifier2_shouldComputeCorrectAverage() {
        // Tiers: 100, 200, 400, 800, 1600, 3200 => sum = 6300, avg = 1050
        assertThat(BalancingService.avgXpAcrossTiers(100.0, 2.0)).isEqualTo(1050.0);
    }

    @Test
    void avgXpAcrossTiers_withModifier3_shouldComputeCorrectAverage() {
        // Tiers: 10, 30, 90, 270, 810, 2430 => sum = 3640, avg = 3640/6 ≈ 606.67
        assertThat(BalancingService.avgXpAcrossTiers(10.0, 3.0)).isCloseTo(606.67, within(0.01));
    }

    // --- frequencyToActionsPerHour ---

    @Test
    void frequencyToActionsPerHour_shouldMapCorrectly() {
        assertThat(BalancingService.frequencyToActionsPerHour(1)).isEqualTo(30.0);
        assertThat(BalancingService.frequencyToActionsPerHour(2)).isEqualTo(72.0);
        assertThat(BalancingService.frequencyToActionsPerHour(3)).isEqualTo(180.0);
        assertThat(BalancingService.frequencyToActionsPerHour(4)).isEqualTo(360.0);
        assertThat(BalancingService.frequencyToActionsPerHour(5)).isEqualTo(720.0);
    }

    @Test
    void frequencyToActionsPerHour_shouldHandleOutOfRange() {
        assertThat(BalancingService.frequencyToActionsPerHour(0)).isEqualTo(30.0);
        assertThat(BalancingService.frequencyToActionsPerHour(-1)).isEqualTo(30.0);
        assertThat(BalancingService.frequencyToActionsPerHour(6)).isEqualTo(720.0);
        assertThat(BalancingService.frequencyToActionsPerHour(10)).isEqualTo(720.0);
    }

    // --- ACTION_XP_TOO_HIGH_FOR_FREQUENCY ---

    @Test
    void analyzeBalance_shouldDetectActionXpTooHighForFrequency() {
        stubAnalyzeBalanceDefaults();
        // freq 5 → 720 actions/h, baseXp=100, avgTierXp=100
        // skillXpPerHour = 100 * 0.70 * 720 = 50400
        // threshold = 290000 / 40 = 7250
        // 50400 > 7250 => flagged
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("OP_Block_Place").baseXp(100.0).usageFrequency(5).distributions(List.of()).build();

        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_XP_TOO_HIGH_FOR_FREQUENCY &&
                        i.message().contains("OP_Block_Place"));
    }

    @Test
    void analyzeBalance_shouldNotFlagLowFreqActionForXpTooHigh() {
        stubAnalyzeBalanceDefaults();
        // freq 1-2 actions are skipped (< 3)
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Rare_Repair").baseXp(500.0).usageFrequency(1).distributions(List.of()).build();

        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_XP_TOO_HIGH_FOR_FREQUENCY);
    }

    @Test
    void analyzeBalance_shouldNotFlagReasonableHighFreqAction() {
        stubAnalyzeBalanceDefaults();
        // freq 5 → 720 actions/h, baseXp=5, avgTierXp=5
        // skillXpPerHour = 5 * 0.70 * 720 = 2520
        // threshold = 290000 / 40 = 7250
        // 2520 < 7250 => not flagged
        var action = SkillActionDTO.builder().id(1L).skillId(1L).skillName("Combat")
                .name("Block_Place").baseXp(5.0).usageFrequency(5).distributions(List.of()).build();

        when(skillActionService.findAll()).thenReturn(List.of(action));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).noneMatch(i ->
                i.type() == BalancingService.BalanceIssueType.ACTION_XP_TOO_HIGH_FOR_FREQUENCY);
    }
}
