package com.gamedata.service;

import com.gamedata.domain.dto.ItemDTO;
import com.gamedata.domain.dto.ResearchDTO;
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

    private BalancingService balancingService;

    @BeforeEach
    void setUp() {
        balancingService = new BalancingService(researchService, itemService);
    }

    @Test
    void calculateGameplayWeight_shouldCalculateCorrectly() {
        ResearchDTO research = new ResearchDTO(
                1L, "Advanced Weapons", 3, "Description",
                1L, "Combat", Set.of(2L, 3L), List.of("Prereq1", "Prereq2"),
                5, List.of("Item1", "Item2", "Item3", "Item4", "Item5"), 0.0
        );
        // Child research that has research 1L as prerequisite
        ResearchDTO childResearch = new ResearchDTO(
                2L, "Child", 4, "", null, "", Set.of(1L), List.of(), 0, List.of(), 0.0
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
                1L, "Basic Research", 1, "Description",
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
        ResearchDTO tier1Research = new ResearchDTO(1L, "R1", 1, "", null, "", Set.of(), List.of(), 0, List.of(), 0.0);
        ResearchDTO tier2Research1 = new ResearchDTO(2L, "R2", 2, "", null, "", Set.of(), List.of(), 0, List.of(), 0.0);
        ResearchDTO tier2Research2 = new ResearchDTO(3L, "R3", 2, "", null, "", Set.of(), List.of(), 0, List.of(), 0.0);
        ResearchDTO tier3Research = new ResearchDTO(4L, "R4", 3, "", null, "", Set.of(), List.of(), 0, List.of(), 0.0);

        when(researchService.findAll()).thenReturn(List.of(tier1Research, tier2Research1, tier2Research2, tier3Research));

        var result = balancingService.getResearchCountByTier();

        assertThat(result)
                .containsEntry(1, 1L)
                .containsEntry(2, 2L)
                .containsEntry(3, 1L);
    }

    @Test
    void getItemCountByType_shouldGroupCorrectly() {
        ItemDTO weapon1 = new ItemDTO(1L, "Sword", "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, "");
        ItemDTO weapon2 = new ItemDTO(2L, "Axe", "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, "");
        ItemDTO building = new ItemDTO(3L, "House", "Building", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, "");

        when(itemService.findAll()).thenReturn(List.of(weapon1, weapon2, building));

        var result = balancingService.getItemCountByType();

        assertThat(result)
                .containsEntry("Weapon", 2L)
                .containsEntry("Building", 1L);
    }

    @Test
    void findOverpoweredResearches_shouldReturnResearchesAboveThreshold() {
        ResearchDTO normalResearch = new ResearchDTO(
                1L, "Normal", 1, "", null, "", Set.of(), List.of(), 0, List.of(), 0.0
        );
        // Research with 20 items = 60 weight (20 * 3)
        ResearchDTO overpoweredResearch = new ResearchDTO(
                2L, "Overpowered", 6, "", null, "", Set.of(), List.of(),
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
                1L, "Isolated", 1, "", null, "", Set.of(), List.of(), 0, List.of(), 0.0
        );

        when(researchService.findAll()).thenReturn(List.of(isolatedResearch));
        when(researchService.findIsolatedResearches()).thenReturn(List.of(isolatedResearch));
        when(itemService.findItemsWithoutResearch()).thenReturn(List.of());

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(issue ->
                issue.type() == BalancingService.BalanceIssueType.ISOLATED_RESEARCH &&
                        issue.message().contains("Isolated"));
    }

    @Test
    void analyzeBalance_shouldDetectOrphanItems() {
        ItemDTO orphanItem = new ItemDTO(
                1L, "Orphan Sword", "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), null, ""
        );

        when(researchService.findAll()).thenReturn(List.of());
        when(researchService.findIsolatedResearches()).thenReturn(List.of());
        when(itemService.findItemsWithoutResearch()).thenReturn(List.of(orphanItem));

        var issues = balancingService.analyzeBalance();

        assertThat(issues).anyMatch(issue ->
                issue.type() == BalancingService.BalanceIssueType.ORPHAN_ITEM &&
                        issue.message().contains("Orphan Sword"));
    }

    @Test
    void getStatistics_shouldCalculateCorrectly() {
        ResearchDTO research1 = new ResearchDTO(1L, "R1", 1, "", null, "", Set.of(), List.of(), 2, List.of(), 0.0);
        ResearchDTO research2 = new ResearchDTO(2L, "R2", 2, "", null, "", Set.of(1L), List.of(), 3, List.of(), 0.0);
        ItemDTO item1 = new ItemDTO(1L, "Item1", "Weapon", 1, "", Set.of(), List.of(), Set.of(), List.of(), 1L, "R1");
        ItemDTO item2 = new ItemDTO(2L, "Item2", "Tool", 1, "", Set.of(), List.of(), Set.of(), List.of(), 1L, "R1");

        when(researchService.findAll()).thenReturn(List.of(research1, research2));
        when(itemService.findAll()).thenReturn(List.of(item1, item2));
        when(researchService.findIsolatedResearches()).thenReturn(List.of());
        when(itemService.findItemsWithoutResearch()).thenReturn(List.of());

        var stats = balancingService.getStatistics();

        assertThat(stats.totalResearches()).isEqualTo(2);
        assertThat(stats.totalItems()).isEqualTo(2);
        assertThat(stats.averageItemsPerResearch()).isEqualTo(2.5); // (2+3)/2
        assertThat(stats.averagePrerequisites()).isEqualTo(0.5); // (0+1)/2
    }
}
