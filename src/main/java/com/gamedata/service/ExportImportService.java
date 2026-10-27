package com.gamedata.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.gamedata.domain.dto.*;
import com.opencsv.CSVWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExportImportService {

    private static final String DESCRIPTION = "description";

    private final SkillService skillService;
    private final ResourceTypeService resourceTypeService;
    private final MaterialService materialService;
    private final ItemService itemService;
    private final ResearchService researchService;

    private ObjectMapper createMapper() {
        var mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
        return mapper;
    }

    // --- JSON Export/Import ---

    public void exportToJson(Path filePath) throws IOException {
        log.info("Exporting data to JSON: {}", filePath);
        var exportData = new ExportData(
                skillService.findAll(), resourceTypeService.findAll(),
                materialService.findAll(), itemService.findAll(), researchService.findAll());
        createMapper().writeValue(filePath.toFile(), exportData);
        log.info("Export completed successfully");
    }

    /**
     * Imports everything in a single transaction: a failure at any step rolls the
     * whole import back instead of leaving a partially populated database.
     */
    @Transactional(rollbackFor = Exception.class)
    public void importFromJson(Path filePath) throws IOException {
        log.info("Importing data from JSON: {}", filePath);
        var importData = createMapper().readValue(filePath.toFile(), ExportData.class);

        var skillMap = importEntities(importData.skills(), this::importSkill);
        var rtMap = importEntities(importData.resourceTypes(), this::importResourceType);
        var materialMap = importEntities(importData.materials(), m -> importMaterial(m, rtMap));
        var researchMap = importEntities(importData.researches(), r -> importResearch(r, skillMap));

        linkResearchPrerequisites(importData.researches(), researchMap);
        importItems(importData.items(), materialMap, rtMap, researchMap);

        log.info("Import completed successfully");
    }

    private <T> Map<Long, Long> importEntities(List<T> entities, Function<T, Map.Entry<Long, Long>> importer) {
        var mapping = new HashMap<Long, Long>();
        for (var entity : entities) {
            var entry = importer.apply(entity);
            mapping.put(entry.getKey(), entry.getValue());
        }
        return mapping;
    }

    private Map.Entry<Long, Long> importSkill(SkillDTO skill) {
        var created = skillService.create(SkillDTO.builder()
                .code(skill.code()).name(skill.name()).description(skill.description())
                .color(skill.color()).category(skill.category())
                .characteristicLinks(skill.characteristicLinks())
                .abilityCount(0).actionCount(0).build());
        return Map.entry(skill.id(), created.id());
    }

    private Map.Entry<Long, Long> importResourceType(ResourceTypeDTO rt) {
        var created = resourceTypeService.create(new ResourceTypeDTO(
                null, rt.code(), rt.name(), rt.description(), rt.durability(),
                rt.weight(), rt.inflammability(), rt.decayRate(), 0));
        return Map.entry(rt.id(), created.id());
    }

    private Map.Entry<Long, Long> importMaterial(MaterialDTO material, Map<Long, Long> rtMap) {
        var newRtId = remapId(material.resourceTypeId(), rtMap);
        var created = materialService.create(new MaterialDTO(null, material.code(), material.name(), material.tier(), newRtId, ""));
        return Map.entry(material.id(), created.id());
    }

    private Map.Entry<Long, Long> importResearch(ResearchDTO research, Map<Long, Long> skillMap) {
        var newSkillId = remapId(research.skillId(), skillMap);
        var created = researchService.create(new ResearchDTO(
                null, research.code(), research.name(), research.tier(), research.description(),
                newSkillId, "", Set.of(), List.of(), 0, List.of(), research.gameplayWeight()));
        return Map.entry(research.id(), created.id());
    }

    private void linkResearchPrerequisites(List<ResearchDTO> researches, Map<Long, Long> researchMap) {
        for (var research : researches) {
            var prereqIds = research.prerequisiteIds();
            if (prereqIds != null && !prereqIds.isEmpty()) {
                var newPrereqIds = remapIds(prereqIds, researchMap);
                if (!newPrereqIds.isEmpty()) {
                    var newId = researchMap.get(research.id());
                    researchService.findById(newId).ifPresent(r -> researchService.update(new ResearchDTO(
                            r.id(), r.code(), r.name(), r.tier(), r.description(),
                            r.skillId(), r.skillName(), newPrereqIds, List.of(),
                            r.unlockedItemCount(), r.unlockedItemNames(), r.gameplayWeight())));
                }
            }
        }
    }

    private void importItems(List<ItemDTO> items, Map<Long, Long> materialMap, Map<Long, Long> rtMap, Map<Long, Long> researchMap) {
        for (var item : items) {
            itemService.create(new ItemDTO(
                    null, item.code(), item.name(), item.type(), item.tier(), item.description(),
                    remapIds(item.materialIds(), materialMap), List.of(),
                    remapIds(item.resourceTypeIds(), rtMap), List.of(),
                    remapId(item.researchId(), researchMap), ""));
        }
    }

    private static Long remapId(Long oldId, Map<Long, Long> mapping) {
        return oldId != null ? mapping.get(oldId) : null;
    }

    private static Set<Long> remapIds(Set<Long> oldIds, Map<Long, Long> mapping) {
        if (oldIds == null || oldIds.isEmpty()) return Set.of();
        return oldIds.stream()
                .map(mapping::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    // --- CSV Export ---

    public void exportToCsv(Path directory) throws IOException {
        log.info("Exporting data to CSV in: {}", directory);
        Files.createDirectories(directory);

        exportSkillsToCsv(directory.resolve("skills.csv"));
        exportResourceTypesToCsv(directory.resolve("resource_types.csv"));
        exportMaterialsToCsv(directory.resolve("materials.csv"));
        exportItemsToCsv(directory.resolve("items.csv"));
        exportResearchesToCsv(directory.resolve("researches.csv"));

        log.info("CSV export completed successfully");
    }

    private void exportSkillsToCsv(Path filePath) throws IOException {
        try (var writer = new CSVWriter(new FileWriter(filePath.toFile()))) {
            writer.writeNext(new String[]{"id", "code", "name", DESCRIPTION});
            for (var skill : skillService.findAll()) {
                writer.writeNext(new String[]{
                        String.valueOf(skill.id()), skill.code(), skill.name(), skill.description()
                });
            }
        }
    }

    private void exportResourceTypesToCsv(Path filePath) throws IOException {
        try (var writer = new CSVWriter(new FileWriter(filePath.toFile()))) {
            writer.writeNext(new String[]{"id", "code", "name", DESCRIPTION, "durability", "weight", "inflammability", "decayRate"});
            for (var rt : resourceTypeService.findAll()) {
                writer.writeNext(new String[]{
                        String.valueOf(rt.id()), rt.code(), rt.name(), rt.description(),
                        String.valueOf(rt.durability()), String.valueOf(rt.weight()),
                        String.valueOf(rt.inflammability()), String.valueOf(rt.decayRate())
                });
            }
        }
    }

    private void exportMaterialsToCsv(Path filePath) throws IOException {
        try (var writer = new CSVWriter(new FileWriter(filePath.toFile()))) {
            writer.writeNext(new String[]{"id", "code", "name", "tier", "resourceTypeId"});
            for (var material : materialService.findAll()) {
                writer.writeNext(new String[]{
                        String.valueOf(material.id()), material.code(), material.name(),
                        String.valueOf(material.tier()),
                        material.resourceTypeId() != null ? String.valueOf(material.resourceTypeId()) : ""
                });
            }
        }
    }

    private void exportItemsToCsv(Path filePath) throws IOException {
        try (var writer = new CSVWriter(new FileWriter(filePath.toFile()))) {
            writer.writeNext(new String[]{"id", "code", "name", "type", "tier", DESCRIPTION, "researchId"});
            for (var item : itemService.findAll()) {
                writer.writeNext(new String[]{
                        String.valueOf(item.id()), item.code(), item.name(), item.type(),
                        String.valueOf(item.tier()), item.description(),
                        item.researchId() != null ? String.valueOf(item.researchId()) : ""
                });
            }
        }
    }

    private void exportResearchesToCsv(Path filePath) throws IOException {
        try (var writer = new CSVWriter(new FileWriter(filePath.toFile()))) {
            writer.writeNext(new String[]{"id", "code", "name", "tier", DESCRIPTION, "skillId", "gameplayWeight"});
            for (var research : researchService.findAll()) {
                writer.writeNext(new String[]{
                        String.valueOf(research.id()), research.code(), research.name(),
                        String.valueOf(research.tier()), research.description(),
                        research.skillId() != null ? String.valueOf(research.skillId()) : "",
                        research.gameplayWeight() != null ? String.valueOf(research.gameplayWeight()) : "0"
                });
            }
        }
    }

    public record ExportData(List<SkillDTO> skills, List<ResourceTypeDTO> resourceTypes, List<MaterialDTO> materials, List<ItemDTO> items, List<ResearchDTO> researches) {}
}
