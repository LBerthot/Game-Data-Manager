package com.gamedata.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gamedata.domain.dto.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExportImportServiceTest {

    @Mock private SkillService skillService;
    @Mock private ResourceTypeService resourceTypeService;
    @Mock private MaterialService materialService;
    @Mock private ItemService itemService;
    @Mock private ResearchService researchService;

    private ExportImportService exportImportService;

    @BeforeEach
    void setUp() {
        exportImportService = new ExportImportService(skillService, resourceTypeService, materialService, itemService, researchService);
    }

    @Test
    void exportToJson_shouldCallAllServicesAndWriteFile(@TempDir Path tempDir) throws IOException {
        var filePath = tempDir.resolve("export.json");

        when(skillService.findAll()).thenReturn(List.of());
        when(resourceTypeService.findAll()).thenReturn(List.of());
        when(materialService.findAll()).thenReturn(List.of());
        when(itemService.findAll()).thenReturn(List.of());
        when(researchService.findAll()).thenReturn(List.of());

        exportImportService.exportToJson(filePath);

        assertThat(filePath).exists();
        verify(skillService).findAll();
        verify(resourceTypeService).findAll();
        verify(materialService).findAll();
        verify(itemService).findAll();
        verify(researchService).findAll();
    }

    @Test
    void exportToJson_shouldExportDataCorrectly(@TempDir Path tempDir) throws IOException {
        var filePath = tempDir.resolve("export.json");
        var skill = new SkillDTO(1L, "Combat", "Combat desc", "#ff0000");
        var resourceType = new ResourceTypeDTO(1L, "Metal", "Metal desc", 100.0, 50.0, 0.1, 0.01, 0);
        var material = new MaterialDTO(1L, "Iron", 1, null, null);
        var item = new ItemDTO(1L, "Sword", "Weapon", 1, "A sword", Set.of(), List.of(), Set.of(), List.of(), null, null);
        var research = new ResearchDTO(1L, "Weapons", 1, "Research", null, null, Set.of(), List.of(), 0, List.of(), 0.0);

        when(skillService.findAll()).thenReturn(List.of(skill));
        when(resourceTypeService.findAll()).thenReturn(List.of(resourceType));
        when(materialService.findAll()).thenReturn(List.of(material));
        when(itemService.findAll()).thenReturn(List.of(item));
        when(researchService.findAll()).thenReturn(List.of(research));

        exportImportService.exportToJson(filePath);

        var content = Files.readString(filePath);
        assertThat(content).contains("Combat").contains("Metal").contains("Sword");
    }

    @Test
    void importFromJson_shouldCreateEntities(@TempDir Path tempDir) throws IOException {
        var filePath = tempDir.resolve("import.json");
        var exportData = new ExportImportService.ExportData(
                List.of(new SkillDTO(1L, "Combat", "Combat desc", "#ff0000")),
                List.of(new ResourceTypeDTO(2L, "Metal", "Metal desc", 100.0, 50.0, 0.1, 0.01, 0)),
                List.of(new MaterialDTO(3L, "Iron", 1, 2L, "Metal")),
                List.of(),
                List.of(new ResearchDTO(4L, "Weapons", 1, "Research", 1L, "Combat", Set.of(), List.of(), 0, List.of(), 0.0))
        );

        new ObjectMapper().writeValue(filePath.toFile(), exportData);

        when(skillService.create(any())).thenReturn(new SkillDTO(10L, "Combat", "Combat desc", "#ff0000"));
        when(resourceTypeService.create(any())).thenReturn(new ResourceTypeDTO(20L, "Metal", "Metal desc", 100.0, 50.0, 0.1, 0.01, 0));
        when(materialService.create(any())).thenReturn(new MaterialDTO(30L, "Iron", 1, 20L, "Metal"));
        when(researchService.create(any())).thenReturn(new ResearchDTO(40L, "Weapons", 1, "Research", 10L, "Combat", Set.of(), List.of(), 0, List.of(), 0.0));

        exportImportService.importFromJson(filePath);

        verify(skillService).create(any());
        verify(resourceTypeService).create(any());
        verify(materialService).create(any());
        verify(researchService).create(any());
    }

    @Test
    void exportToCsv_shouldCreateDirectoryAndFiles(@TempDir Path tempDir) throws IOException {
        var exportDir = tempDir.resolve("csv_export");

        when(skillService.findAll()).thenReturn(List.of());
        when(resourceTypeService.findAll()).thenReturn(List.of());
        when(materialService.findAll()).thenReturn(List.of());
        when(itemService.findAll()).thenReturn(List.of());
        when(researchService.findAll()).thenReturn(List.of());

        exportImportService.exportToCsv(exportDir);

        assertThat(exportDir).exists();
        assertThat(exportDir.resolve("skills.csv")).exists();
        assertThat(exportDir.resolve("resource_types.csv")).exists();
        assertThat(exportDir.resolve("materials.csv")).exists();
        assertThat(exportDir.resolve("items.csv")).exists();
        assertThat(exportDir.resolve("researches.csv")).exists();
    }

    @Test
    void exportToCsv_shouldWriteCorrectData(@TempDir Path tempDir) throws IOException {
        var exportDir = tempDir.resolve("csv_export");
        var skill = new SkillDTO(1L, "Combat", "Combat desc", "#ff0000");
        var resourceType = new ResourceTypeDTO(1L, "Metal", "Metal desc", 100.0, 50.0, 0.1, 0.01, 0);
        var material = new MaterialDTO(1L, "Iron", 1, 1L, "Metal");
        var item = new ItemDTO(1L, "Sword", "Weapon", 1, "A sword", Set.of(), List.of(), Set.of(), List.of(), 1L, "Combat");
        var research = new ResearchDTO(1L, "Weapons", 1, "Research", 1L, "Combat", Set.of(), List.of(), 0, List.of(), 0.0);

        when(skillService.findAll()).thenReturn(List.of(skill));
        when(resourceTypeService.findAll()).thenReturn(List.of(resourceType));
        when(materialService.findAll()).thenReturn(List.of(material));
        when(itemService.findAll()).thenReturn(List.of(item));
        when(researchService.findAll()).thenReturn(List.of(research));

        exportImportService.exportToCsv(exportDir);

        var skillsContent = Files.readString(exportDir.resolve("skills.csv"));
        assertThat(skillsContent).contains("Combat").contains("\"id\",\"name\",\"description\"");
    }

    @Test
    void importFromJson_shouldHandlePrerequisites(@TempDir Path tempDir) throws IOException {
        var filePath = tempDir.resolve("import.json");
        var exportData = new ExportImportService.ExportData(
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new ResearchDTO(1L, "Basic", 1, "", null, null, Set.of(), List.of(), 0, List.of(), 0.0),
                        new ResearchDTO(2L, "Advanced", 2, "", null, null, Set.of(1L), List.of("Basic"), 0, List.of(), 0.0)
                )
        );

        new ObjectMapper().writeValue(filePath.toFile(), exportData);

        var basicResearch = new ResearchDTO(10L, "Basic", 1, "", null, null, Set.of(), List.of(), 0, List.of(), 0.0);
        var advancedResearch = new ResearchDTO(20L, "Advanced", 2, "", null, null, Set.of(), List.of(), 0, List.of(), 0.0);

        when(researchService.create(any()))
                .thenReturn(basicResearch, advancedResearch);
        when(researchService.findById(20L)).thenReturn(Optional.of(advancedResearch));

        exportImportService.importFromJson(filePath);

        verify(researchService, times(2)).create(any());
    }

    @Test
    void importFromJson_shouldHandleItemsWithRelations(@TempDir Path tempDir) throws IOException {
        var filePath = tempDir.resolve("import.json");
        var exportData = new ExportImportService.ExportData(
                List.of(),
                List.of(new ResourceTypeDTO(1L, "Metal", "Desc", 100.0, 50.0, 0.1, 0.01, 0)),
                List.of(new MaterialDTO(2L, "Iron", 1, 1L, "Metal")),
                List.of(new ItemDTO(3L, "Sword", "Weapon", 1, "", Set.of(2L), List.of("Iron"), Set.of(1L), List.of("Metal"), null, null)),
                List.of()
        );

        new ObjectMapper().writeValue(filePath.toFile(), exportData);

        when(resourceTypeService.create(any())).thenReturn(new ResourceTypeDTO(10L, "Metal", "Desc", 100.0, 50.0, 0.1, 0.01, 0));
        when(materialService.create(any())).thenReturn(new MaterialDTO(20L, "Iron", 1, 10L, "Metal"));

        exportImportService.importFromJson(filePath);

        verify(itemService).create(any());
    }
}
