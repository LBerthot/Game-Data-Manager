package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.AbilityDTO;
import com.gamedata.service.AbilityService;
import com.gamedata.service.CharacteristicService;
import com.gamedata.service.SkillService;
import com.gamedata.ui.components.TableColumns;
import com.gamedata.ui.dialogs.AbilityDialog;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

import java.util.List;
import java.util.stream.Stream;

public class AbilityView extends AbstractCrudView<AbilityDTO> {

    private static final String ALL_SKILLS = "All";

    private final AbilityService abilityService;
    private final SkillService skillService;
    private final CharacteristicService characteristicService;
    private final ComboBox<String> skillFilter;
    private final ComboBox<String> levelOperator;
    private final Spinner<Integer> levelFilterValue;

    public AbilityView() {
        super("Abilities");
        this.abilityService = SpringContext.getBean(AbilityService.class);
        this.skillService = SpringContext.getBean(SkillService.class);
        this.characteristicService = SpringContext.getBean(CharacteristicService.class);

        skillFilter = new ComboBox<>();
        skillFilter.getItems().add(ALL_SKILLS);
        skillFilter.setValue(ALL_SKILLS);
        skillFilter.setPrefWidth(150);
        skillFilter.setOnAction(_ -> applyFilters());

        levelOperator = new ComboBox<>();
        levelOperator.getItems().addAll("--", "=", ">=", "<=");
        levelOperator.setValue("--");
        levelOperator.setPrefWidth(70);
        levelOperator.setOnAction(_ -> applyFilters());

        levelFilterValue = new Spinner<>(1, 100, 1, 1);
        levelFilterValue.setPrefWidth(80);
        levelFilterValue.setEditable(true);
        levelFilterValue.valueProperty().addListener((_, _, _) -> applyFilters());

        HBox filterBar = new HBox(10);
        filterBar.getChildren().addAll(
                new Label("Skill/Charac:"), skillFilter,
                new Label("Level:"), levelOperator, levelFilterValue);

        initialize(filterBar);
    }

    @Override
    protected List<TableColumn<AbilityDTO, ?>> createColumns() {
        TableColumn<AbilityDTO, String> linkedToCol = TableColumns.column("Linked To", 180, a -> {
            if (a.skillName() != null && !a.skillName().isEmpty()) return "Skill: ".concat(a.skillName());
            if (a.characteristicName() != null && !a.characteristicName().isEmpty()) return "Charac: ".concat(a.characteristicName());
            return "";
        });

        return List.of(
                TableColumns.idColumn(AbilityDTO::id),
                TableColumns.column("Code", 120, AbilityDTO::code),
                TableColumns.column("Name", 180, AbilityDTO::name),
                linkedToCol,
                TableColumns.intColumn("Unlock Level", 100, a -> a.unlockLevel() != null ? a.unlockLevel() : 0),
                TableColumns.column("Effect", 250, AbilityDTO::effectDescription));
    }

    @Override
    protected List<AbilityDTO> loadItems() {
        return abilityService.findAll();
    }

    @Override
    protected void afterRefresh() {
        var linkedNames = Stream.concat(items.stream().map(AbilityDTO::skillName), items.stream().map(AbilityDTO::characteristicName))
                .filter(s -> s != null && !s.isEmpty())
                .distinct()
                .sorted()
                .toList();
        rebuildCombo(skillFilter, ALL_SKILLS, linkedNames);
    }

    @Override
    protected Dialog<AbilityDTO> buildDialog(AbilityDTO existing) {
        return new AbilityDialog(existing, skillService.findAll(), characteristicService.findAll());
    }

    @Override
    protected Long idOf(AbilityDTO item) {
        return item.id();
    }

    @Override
    protected String nameOf(AbilityDTO item) {
        return item.name();
    }

    @Override
    protected String entityLabel() {
        return "Ability";
    }

    @Override
    protected void applyFilters() {
        var filter = searchText() == null ? "" : searchText().toLowerCase();
        var skillValue = skillFilter.getValue();
        var lvlOp = levelOperator.getValue();
        var lvlVal = levelFilterValue.getValue();

        filteredItems.setPredicate(a -> {
            boolean matchesSearch = filter.isEmpty() ||
                    containsIgnoreCase(a.name(), filter) ||
                    containsIgnoreCase(a.code(), filter) ||
                    containsIgnoreCase(a.skillName(), filter) ||
                    containsIgnoreCase(a.characteristicName(), filter) ||
                    containsIgnoreCase(a.description(), filter);

            boolean matchesSkill = skillValue == null || skillValue.equals(ALL_SKILLS) ||
                    skillValue.equals(a.skillName()) || skillValue.equals(a.characteristicName());

            boolean matchesLevel = true;
            if (lvlOp != null && !"--".equals(lvlOp) && a.unlockLevel() != null && lvlVal != null) {
                matchesLevel = switch (lvlOp) {
                    case "=" -> a.unlockLevel().equals(lvlVal);
                    case ">=" -> a.unlockLevel() >= lvlVal;
                    case "<=" -> a.unlockLevel() <= lvlVal;
                    default -> true;
                };
            }

            return matchesSearch && matchesSkill && matchesLevel;
        });
    }

    @Override
    protected void createItem(AbilityDTO item) {
        abilityService.create(item);
    }

    @Override
    protected void updateItem(AbilityDTO item) {
        abilityService.update(item);
    }

    @Override
    protected void deleteItem(AbilityDTO item) {
        abilityService.delete(item.id());
    }
}
