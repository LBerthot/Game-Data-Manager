package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.ActionCharacteristicDistributionDTO;
import com.gamedata.domain.dto.CharacteristicDTO;
import com.gamedata.domain.dto.SkillActionDTO;
import com.gamedata.service.CharacteristicService;
import com.gamedata.service.SkillActionService;
import com.gamedata.service.SkillService;
import com.gamedata.ui.components.TableColumns;
import com.gamedata.ui.dialogs.SkillActionDialog;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public class ActionView extends AbstractCrudView<SkillActionDTO> {

    private static final String ALL_SKILLS = "All Skills";
    private static final String ALL_CHARACTERISTICS = "All Characteristics";

    private final SkillActionService skillActionService;
    private final SkillService skillService;
    private final CharacteristicService characteristicService;
    private final ComboBox<String> skillFilter;
    private final ComboBox<String> characteristicFilter;
    private TableColumn<SkillActionDTO, String> distributionsColumn;
    private boolean refreshing;

    public ActionView() {
        super("Actions");
        this.skillActionService = SpringContext.getBean(SkillActionService.class);
        this.skillService = SpringContext.getBean(SkillService.class);
        this.characteristicService = SpringContext.getBean(CharacteristicService.class);

        skillFilter = new ComboBox<>();
        skillFilter.getItems().add(ALL_SKILLS);
        skillFilter.setValue(ALL_SKILLS);
        skillFilter.setOnAction(_ -> applyFilters());

        characteristicFilter = new ComboBox<>();
        characteristicFilter.getItems().add(ALL_CHARACTERISTICS);
        characteristicFilter.setValue(ALL_CHARACTERISTICS);
        characteristicFilter.setOnAction(_ -> applyFilters());

        HBox filterBar = new HBox(10);
        filterBar.getChildren().addAll(
                new Label("Skill:"), skillFilter,
                new Label("Characteristic:"), characteristicFilter
        );

        initialize(filterBar);
    }

    @Override
    protected List<TableColumn<SkillActionDTO, ?>> createColumns() {
        TableColumn<SkillActionDTO, String> usageCol = TableColumns.column("Usage Freq.", 130, action -> {
            var freq = action.usageFrequency();
            if (freq == null) return "?";
            return switch (freq) {
                case 1 -> "1 - Very Rare";
                case 2 -> "2 - Rare";
                case 3 -> "3 - Moderate";
                case 4 -> "4 - Frequent";
                case 5 -> "5 - Very Frequent";
                default -> String.valueOf(freq);
            };
        });

        distributionsColumn = new TableColumn<>("Distributions");
        distributionsColumn.setCellValueFactory(cell -> new SimpleStringProperty(getDistributionSortValue(cell.getValue())));
        distributionsColumn.setCellFactory(_ -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setText(null);
                    return;
                }
                setText(getDistributionDisplayValue(getTableRow().getItem()));
            }
        });
        distributionsColumn.setPrefWidth(200);

        return List.of(
                TableColumns.idColumn(SkillActionDTO::id),
                TableColumns.column("Code", 120, SkillActionDTO::code),
                TableColumns.column("Name", 200, SkillActionDTO::name),
                TableColumns.column("Skill", 150, SkillActionDTO::skillName),
                TableColumns.doubleColumn("Base XP", 100, SkillActionDTO::baseXp),
                TableColumns.doubleColumn("Tier Modifier", 110, SkillActionDTO::tierModifier),
                usageCol,
                distributionsColumn);
    }

    @Override
    protected List<SkillActionDTO> loadItems() {
        return skillActionService.findAll();
    }

    @Override
    protected void afterRefresh() {
        refreshing = true;
        try {
            var currentCharacteristicCode = getSelectedCharacteristicCode();

            rebuildCombo(skillFilter, ALL_SKILLS, items.stream()
                    .map(SkillActionDTO::skillName)
                    .filter(s -> s != null && !s.isEmpty())
                    .distinct()
                    .sorted()
                    .toList());

            var characteristicsMap = characteristicService.findAll().stream()
                    .collect(Collectors.toMap(
                            CharacteristicDTO::code,
                            c -> c,
                            (c1, _) -> c1
                    ));
            var characteristicEntries = characteristicsMap.keySet().stream()
                    .filter(c -> c != null && !c.isEmpty())
                    .sorted()
                    .map(code -> {
                        var c = characteristicsMap.get(code);
                        return c != null ? code.concat(" - ").concat(c.name()) : code;
                    })
                    .toList();

            characteristicFilter.getItems().setAll(ALL_CHARACTERISTICS);
            characteristicFilter.getItems().addAll(characteristicEntries);
            var newValue = characteristicFilter.getItems().stream()
                    .filter(item -> item.equals(ALL_CHARACTERISTICS) || (currentCharacteristicCode != null && !currentCharacteristicCode.equals(ALL_CHARACTERISTICS) && item.startsWith(currentCharacteristicCode.concat(" - "))))
                    .findFirst()
                    .orElse(ALL_CHARACTERISTICS);
            characteristicFilter.setValue(newValue);
        } finally {
            refreshing = false;
        }
        applyFilters();
    }

    @Override
    protected Dialog<SkillActionDTO> buildDialog(SkillActionDTO existing) {
        var skills = skillService.findAll();
        if (skills.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "Please create a Skill first.").showAndWait();
            return null;
        }
        return new SkillActionDialog(existing, skills, characteristicService.findAll());
    }

    @Override
    protected Long idOf(SkillActionDTO item) {
        return item.id();
    }

    @Override
    protected String nameOf(SkillActionDTO item) {
        return item.name();
    }

    @Override
    protected String entityLabel() {
        return "Action";
    }

    @Override
    protected void applyFilters() {
        if (refreshing) return;
        var filter = searchText() == null ? "" : searchText().toLowerCase();
        var skillValue = skillFilter.getValue();
        var selectedCharCode = getSelectedCharacteristicCode();

        filteredItems.setPredicate(a -> {
            boolean matchesSearch = filter.isEmpty() || containsIgnoreCase(a.name(), filter) || containsIgnoreCase(a.code(), filter) || containsIgnoreCase(a.skillName(), filter) || containsIgnoreCase(a.description(), filter);
            boolean matchesSkill = skillValue == null || skillValue.equals(ALL_SKILLS) || skillValue.equals(a.skillName());
            boolean matchesCharacteristic = selectedCharCode == null || selectedCharCode.equals(ALL_CHARACTERISTICS) || (a.distributions() != null && a.distributions().stream().anyMatch(d -> selectedCharCode.equals(d.characteristicCode())));
            return matchesSearch && matchesSkill && matchesCharacteristic;
        });

        tableView.refresh();
        if (distributionsColumn != null && tableView.getSortOrder().contains(distributionsColumn)) {
            tableView.sort();
        }
    }

    private String getSelectedCharacteristicCode() {
        var characteristicValue = characteristicFilter.getValue();
        if (characteristicValue == null || characteristicValue.equals(ALL_CHARACTERISTICS)) {
            return characteristicValue;
        }
        return characteristicValue.split(" - ")[0];
    }

    private String getDistributionDisplayValue(SkillActionDTO action) {
        var dists = action.distributions();
        if (dists == null || dists.isEmpty()) return "";
        return dists.stream()
                .map(d -> "%s %.0f%%".formatted(d.characteristicCode(), d.percentage()))
                .collect(Collectors.joining(", "));
    }

    private String getDistributionSortValue(SkillActionDTO action) {
        var selectedCharCode = getSelectedCharacteristicCode();
        if (selectedCharCode == null || selectedCharCode.equals(ALL_CHARACTERISTICS)) {
            return getDistributionDisplayValue(action);
        }

        var percentage = action.distributions() == null ? 0.0 : action.distributions().stream()
                .filter(d -> selectedCharCode.equals(d.characteristicCode()))
                .map(ActionCharacteristicDistributionDTO::percentage)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(0.0);

        return "%09.3f".formatted(percentage);
    }

    @Override
    protected void createItem(SkillActionDTO item) {
        skillActionService.create(item);
    }

    @Override
    protected void updateItem(SkillActionDTO item) {
        skillActionService.update(item);
    }

    @Override
    protected void deleteItem(SkillActionDTO item) {
        skillActionService.delete(item.id());
    }
}
