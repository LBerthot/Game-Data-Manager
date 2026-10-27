package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.SkillDTO;
import com.gamedata.domain.entity.SkillCategory;
import com.gamedata.service.SkillService;
import com.gamedata.ui.components.TableColumns;
import com.gamedata.ui.dialogs.SkillDialog;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public class SkillView extends AbstractCrudView<SkillDTO> {

    private final SkillService skillService;
    private final ComboBox<String> categoryFilter;

    public SkillView() {
        super("Skills");
        this.skillService = SpringContext.getBean(SkillService.class);

        categoryFilter = new ComboBox<>();
        categoryFilter.getItems().add("All");
        for (var cat : SkillCategory.values()) {
            categoryFilter.getItems().add(cat.getDisplayName());
        }
        categoryFilter.setValue("All");
        categoryFilter.setPrefWidth(150);
        categoryFilter.setOnAction(_ -> applyFilters());

        HBox filterBar = new HBox(10);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.getChildren().addAll(new Label("Category:"), categoryFilter);

        initialize(filterBar);
    }

    @Override
    protected List<TableColumn<SkillDTO, ?>> createColumns() {
        TableColumn<SkillDTO, String> characteristicsCol = TableColumns.column("Characteristics", 180, skill -> {
            var links = skill.characteristicLinks();
            if (links == null || links.isEmpty()) return "";
            return links.stream()
                    .map(l -> "%s %.0f%%".formatted(l.characteristicCode(), l.weight()))
                    .collect(Collectors.joining(", "));
        });

        return List.of(
                TableColumns.idColumn(SkillDTO::id),
                TableColumns.column("Code", 100, SkillDTO::code),
                TableColumns.column("Name", 200, SkillDTO::name),
                TableColumns.column("Category", 120, skill -> skill.category() != null ? resolveCategoryDisplayName(skill.category()) : ""),
                characteristicsCol,
                TableColumns.intColumn("Abilities", 100, SkillDTO::abilityCount),
                TableColumns.intColumn("Actions", 100, SkillDTO::actionCount),
                TableColumns.colorColumn(80, SkillDTO::color));
    }

    @Override
    protected List<SkillDTO> loadItems() {
        return skillService.findAll();
    }

    @Override
    protected Dialog<SkillDTO> buildDialog(SkillDTO existing) {
        return new SkillDialog(existing);
    }

    @Override
    protected Long idOf(SkillDTO item) {
        return item.id();
    }

    @Override
    protected String nameOf(SkillDTO item) {
        return item.name();
    }

    @Override
    protected String entityLabel() {
        return "Skill";
    }

    @Override
    protected void applyFilters() {
        var filter = searchText() == null ? "" : searchText().toLowerCase();
        var selectedCategory = categoryFilter.getValue();

        filteredItems.setPredicate(skill -> {
            boolean matchesSearch = filter.isEmpty() ||
                    containsIgnoreCase(skill.name(), filter) ||
                    containsIgnoreCase(skill.code(), filter) ||
                    containsIgnoreCase(skill.description(), filter);

            boolean matchesCategory = "All".equals(selectedCategory) || selectedCategory == null ||
                    (skill.category() != null && Objects.equals(resolveCategoryDisplayName(skill.category()), selectedCategory));

            return matchesSearch && matchesCategory;
        });
    }

    private String resolveCategoryDisplayName(String categoryName) {
        try {
            return SkillCategory.valueOf(categoryName).getDisplayName();
        } catch (IllegalArgumentException _) {
            return categoryName;
        }
    }

    @Override
    protected void createItem(SkillDTO item) {
        skillService.create(item);
    }

    @Override
    protected void updateItem(SkillDTO item) {
        skillService.update(item);
    }

    @Override
    protected void deleteItem(SkillDTO item) {
        skillService.delete(item.id());
    }
}
