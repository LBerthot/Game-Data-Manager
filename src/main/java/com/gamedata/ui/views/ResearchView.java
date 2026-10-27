package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.ResearchDTO;
import com.gamedata.service.ResearchService;
import com.gamedata.service.SkillService;
import com.gamedata.ui.components.TableColumns;
import com.gamedata.ui.dialogs.ResearchDialog;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

import java.util.List;

public class ResearchView extends AbstractCrudView<ResearchDTO> {

    private static final String ALL_TIERS = "All Tiers";
    private static final String ALL_SKILLS = "All Skills";

    private final ResearchService researchService;
    private final SkillService skillService;
    private final ComboBox<String> tierFilter;
    private final ComboBox<String> skillFilter;

    public ResearchView() {
        super("Researches");
        this.researchService = SpringContext.getBean(ResearchService.class);
        this.skillService = SpringContext.getBean(SkillService.class);

        tierFilter = new ComboBox<>();
        tierFilter.getItems().addAll(ALL_TIERS, "Tier 1", "Tier 2", "Tier 3", "Tier 4", "Tier 5", "Tier 6");
        tierFilter.setValue(ALL_TIERS);
        tierFilter.setOnAction(_ -> applyFilters());

        skillFilter = new ComboBox<>();
        skillFilter.getItems().add(ALL_SKILLS);
        skillFilter.setValue(ALL_SKILLS);
        skillFilter.setOnAction(_ -> applyFilters());
        
        HBox filterBar = new HBox(10);
        filterBar.getChildren().addAll(new Label("Tier:"), tierFilter, new Label("Skill:"), skillFilter);

        initialize(filterBar);
    }

    @Override
    protected List<TableColumn<ResearchDTO, ?>> createColumns() {
        TableColumn<ResearchDTO, Integer> prerequisitesCol = TableColumns.intColumn("Prerequisites", 110,
                r -> r.prerequisiteIds() != null ? r.prerequisiteIds().size() : 0);

        return List.of(
                TableColumns.idColumn(ResearchDTO::id),
                TableColumns.column("Code", 120, ResearchDTO::code),
                TableColumns.column("Name", 200, ResearchDTO::name),
                TableColumns.tierColumn(ResearchDTO::tier),
                TableColumns.column("Skill", 120, ResearchDTO::skillName),
                prerequisitesCol,
                TableColumns.intColumn("Items", 80, ResearchDTO::unlockedItemCount),
                TableColumns.doubleColumn("Weight", 80, ResearchDTO::gameplayWeight));
    }

    @Override
    protected List<ResearchDTO> loadItems() {
        return researchService.findAll();
    }

    @Override
    protected void afterRefresh() {
        rebuildCombo(skillFilter, ALL_SKILLS, items.stream()
                .map(ResearchDTO::skillName)
                .filter(s -> s != null && !s.isEmpty())
                .distinct()
                .sorted()
                .toList());
    }

    @Override
    protected Dialog<ResearchDTO> buildDialog(ResearchDTO existing) {
        return new ResearchDialog(existing, skillService.findAll(), researchService.findAll());
    }

    @Override
    protected Long idOf(ResearchDTO item) {
        return item.id();
    }

    @Override
    protected String nameOf(ResearchDTO item) {
        return item.name();
    }

    @Override
    protected String entityLabel() {
        return "Research";
    }

    @Override
    protected String deleteContentText() {
        return "This will also remove it from prerequisites of other researches.";
    }

    @Override
    protected void applyFilters() {
        var filter = searchText() == null ? "" : searchText().toLowerCase();
        var tierValue = tierFilter.getValue();
        var skillValue = skillFilter.getValue();

        filteredItems.setPredicate(r -> {
            boolean matchesSearch = filter.isEmpty() || containsIgnoreCase(r.code(), filter) || containsIgnoreCase(r.name(), filter) || containsIgnoreCase(r.skillName(), filter);
            boolean matchesTier = tierValue == null || tierValue.equals(ALL_TIERS) || r.tier() == Integer.parseInt(tierValue.replace("Tier ", ""));
            boolean matchesSkill = skillValue == null || skillValue.equals(ALL_SKILLS) || skillValue.equals(r.skillName());
            return matchesSearch && matchesTier && matchesSkill;
        });
    }

    @Override
    protected void createItem(ResearchDTO item) {
        researchService.create(item);
    }

    @Override
    protected void updateItem(ResearchDTO item) {
        researchService.update(item);
    }

    @Override
    protected void deleteItem(ResearchDTO item) {
        researchService.delete(item.id());
    }
}
