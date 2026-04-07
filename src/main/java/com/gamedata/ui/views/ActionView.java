package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.ActionCharacteristicDistributionDTO;
import com.gamedata.domain.dto.CharacteristicDTO;
import com.gamedata.domain.dto.SkillActionDTO;
import com.gamedata.domain.dto.SkillDTO;
import com.gamedata.service.CharacteristicService;
import com.gamedata.service.SkillActionService;
import com.gamedata.service.SkillService;
import com.gamedata.ui.components.ActionBar;
import com.gamedata.ui.components.TableSortHelper;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class ActionView extends VBox implements RefreshableView {

    private static final String ALL_SKILLS = "All Skills";
    private static final String ALL_CHARACTERISTICS = "All Characteristics";

    private final SkillActionService skillActionService;
    private final SkillService skillService;
    private final CharacteristicService characteristicService;
    private final TableView<SkillActionDTO> tableView;
    private final ObservableList<SkillActionDTO> actions;
    private final FilteredList<SkillActionDTO> filteredActions;
    private final SortedList<SkillActionDTO> sortedActions;
    private final ActionBar actionBar;
    private final ComboBox<String> skillFilter;
    private final ComboBox<String> characteristicFilter;
    private TableColumn<SkillActionDTO, String> distributionsColumn;
    private boolean refreshing;

    public ActionView() {
        this.skillActionService = SpringContext.getBean(SkillActionService.class);
        this.skillService = SpringContext.getBean(SkillService.class);
        this.characteristicService = SpringContext.getBean(CharacteristicService.class);
        this.actions = FXCollections.observableArrayList();
        this.filteredActions = new FilteredList<>(actions, _ -> true);
        this.sortedActions = new SortedList<>(filteredActions);

        setPadding(new Insets(20));
        setSpacing(15);

        Label title = new Label("Actions");
        title.getStyleClass().add("content-header");

        actionBar = new ActionBar();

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

        setupActionBar();

        tableView = createTableView();
        VBox.setVgrow(tableView, Priority.ALWAYS);

        getChildren().addAll(title, actionBar, filterBar, tableView);

        refresh();
    }

    private void setupActionBar() {
        actionBar.getSearchField().textProperty().addListener((_, _, _) -> applyFilters());
        actionBar.getAddButton().setOnAction(_ -> showAddDialog());
        actionBar.getEditButton().setOnAction(_ -> showEditDialog());
        actionBar.getDeleteButton().setOnAction(_ -> deleteSelected());
        actionBar.getRefreshButton().setOnAction(_ -> refresh());
    }

    private void applyFilters() {
        if (refreshing) return;
        var searchText = actionBar.getSearchField().getText();
        var skillValue = skillFilter.getValue();
        var characteristicValue = characteristicFilter.getValue();
        var selectedCharCode = getSelectedCharacteristicCode();

        filteredActions.setPredicate(a -> {
            boolean matchesSearch = searchText == null || searchText.isEmpty() ||
                    a.name().toLowerCase().contains(searchText.toLowerCase()) ||
                    (a.code() != null && a.code().toLowerCase().contains(searchText.toLowerCase())) ||
                    (a.skillName() != null && a.skillName().toLowerCase().contains(searchText.toLowerCase())) ||
                    (a.description() != null && a.description().toLowerCase().contains(searchText.toLowerCase()));
            boolean matchesSkill = skillValue == null || skillValue.equals(ALL_SKILLS) ||
                    skillValue.equals(a.skillName());
            boolean matchesCharacteristic = selectedCharCode == null || selectedCharCode.equals(ALL_CHARACTERISTICS) ||
                    (a.distributions() != null && a.distributions().stream()
                            .anyMatch(d -> selectedCharCode.equals(d.characteristicCode())));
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
                .reduce((a, b) -> a.concat(", ").concat(b))
                .orElse("");
    }

    private String getDistributionSortValue(SkillActionDTO action) {
        var selectedCharCode = getSelectedCharacteristicCode();
        if (selectedCharCode == null || selectedCharCode.equals(ALL_CHARACTERISTICS)) {
            return getDistributionDisplayValue(action);
        }

        var percentage = action.distributions() == null ? 0.0 : action.distributions().stream()
                .filter(d -> selectedCharCode.equals(d.characteristicCode()))
                .map(ActionCharacteristicDistributionDTO::percentage)
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElse(0.0);

        return "%09.3f".formatted(percentage);
    }

    private TableView<SkillActionDTO> createTableView() {
        TableView<SkillActionDTO> table = new TableView<>();
        sortedActions.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sortedActions);

        var idCol = new TableColumn<SkillActionDTO, Long>("ID");
        idCol.setCellValueFactory(cell -> new SimpleLongProperty(cell.getValue().id()).asObject());
        idCol.setPrefWidth(60);

        var codeCol = new TableColumn<SkillActionDTO, String>("Code");
        codeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().code()));
        codeCol.setPrefWidth(120);

        var nameCol = new TableColumn<SkillActionDTO, String>("Name");
        nameCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().name()));
        nameCol.setPrefWidth(200);

        var skillCol = new TableColumn<SkillActionDTO, String>("Skill");
        skillCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().skillName()));
        skillCol.setPrefWidth(150);

        var baseXpCol = new TableColumn<SkillActionDTO, Double>("Base XP");
        baseXpCol.setCellValueFactory(cell -> new SimpleDoubleProperty(
                cell.getValue().baseXp() != null ? cell.getValue().baseXp() : 0.0).asObject());
        baseXpCol.setPrefWidth(100);

        var tierModCol = new TableColumn<SkillActionDTO, Double>("Tier Modifier");
        tierModCol.setCellValueFactory(cell -> new SimpleDoubleProperty(
                cell.getValue().tierModifier() != null ? cell.getValue().tierModifier() : 0.0).asObject());
        tierModCol.setPrefWidth(110);

        var usageCol = getActionDTOStringTableColumn();

        var distCol = getSkillActionDTOStringTableColumn();
        distributionsColumn = distCol;

        table.getColumns().add(idCol);
        table.getColumns().add(codeCol);
        table.getColumns().add(nameCol);
        table.getColumns().add(skillCol);
        table.getColumns().add(baseXpCol);
        table.getColumns().add(tierModCol);
        table.getColumns().add(usageCol);
        table.getColumns().add(distCol);

        table.getSelectionModel().selectedItemProperty().addListener((_, _, newSel) ->
                actionBar.setSelectionState(newSel != null));

        table.setRowFactory(_ -> {
            var row = new TableRow<SkillActionDTO>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) showEditDialog();
            });
            return row;
        });

        TableSortHelper.install(table);
        return table;
    }

    private static TableColumn<SkillActionDTO, String> getActionDTOStringTableColumn() {
        var usageCol = new TableColumn<SkillActionDTO, String>("Usage Freq.");
        usageCol.setCellValueFactory(cell -> {
            var freq = cell.getValue().usageFrequency();
            if (freq == null) return new SimpleStringProperty("?");
            return new SimpleStringProperty(switch (freq) {
                case 1 -> "1 - Very Rare";
                case 2 -> "2 - Rare";
                case 3 -> "3 - Moderate";
                case 4 -> "4 - Frequent";
                case 5 -> "5 - Very Frequent";
                default -> String.valueOf(freq);
            });
        });
        usageCol.setPrefWidth(130);
        return usageCol;
    }

    private TableColumn<SkillActionDTO, String> getSkillActionDTOStringTableColumn() {
        var distCol = new TableColumn<SkillActionDTO, String>("Distributions");
        distCol.setCellValueFactory(cell -> new SimpleStringProperty(getDistributionSortValue(cell.getValue())));
        distCol.setCellFactory(_ -> new TableCell<>() {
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
        distCol.setPrefWidth(200);
        return distCol;
    }

    private void showAddDialog() {
        List<SkillDTO> skills = skillService.findAll();
        if (skills.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "Please create a Skill first.").showAndWait();
            return;
        }
        createActionDialog(null, skills, characteristicService.findAll()).showAndWait().ifPresent(dto -> {
            skillActionService.create(dto);
            refresh();
        });
    }

    private void showEditDialog() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        createActionDialog(selected, skillService.findAll(), characteristicService.findAll()).showAndWait().ifPresent(dto -> {
            skillActionService.update(dto);
            refresh();
        });
    }

    private Dialog<SkillActionDTO> createActionDialog(SkillActionDTO existing, List<SkillDTO> skills, List<CharacteristicDTO> characteristics) {
        Long existingId = existing != null ? existing.id() : null;
        AtomicBoolean codeExists = new AtomicBoolean(false);
        
        Dialog<SkillActionDTO> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Add Action" : "Edit Action");
        dialog.setHeaderText(existing == null ? "Create a new action" : "Edit action: ".concat(existing.name()));

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(12);
        grid.setPadding(new Insets(20));

        TextField codeField = new TextField();
        codeField.setPromptText("Code (e.g. MINE_IRON)");
        codeField.setPrefWidth(200);

        Label codeErrorLabel = new Label();
        codeErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
        codeErrorLabel.setMinHeight(18);

        TextField nameField = new TextField();
        nameField.setPromptText("Action name");
        nameField.setPrefWidth(300);

        ComboBox<SkillDTO> skillCombo = new ComboBox<>();
        skillCombo.getItems().addAll(skills);
        skillCombo.setPrefWidth(300);
        skillCombo.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(SkillDTO s) { return s == null ? "" : s.code().concat(" - ").concat(s.name()); }
            @Override public SkillDTO fromString(String s) { return null; }
        });

        Spinner<Double> baseXpSpinner = new Spinner<>(0.0, 10000.0,
                existing != null && existing.baseXp() != null ? existing.baseXp() : 10.0, 1.0);
        baseXpSpinner.setEditable(true);
        baseXpSpinner.setPrefWidth(120);
        commitSpinnerOnFocusLoss(baseXpSpinner);

        Spinner<Double> tierModSpinner = new Spinner<>(1.0, 10.0,
                existing != null && existing.tierModifier() != null ? existing.tierModifier() : 1.0, 0.1);
        tierModSpinner.setEditable(true);
        tierModSpinner.setPrefWidth(120);
        commitSpinnerOnFocusLoss(tierModSpinner);

        Spinner<Integer> usageFreqSpinner = new Spinner<>(1, 5,
                existing != null && existing.usageFrequency() != null ? existing.usageFrequency() : 3);
        usageFreqSpinner.setPrefWidth(120);

        TextArea descriptionField = new TextArea();
        descriptionField.setPromptText("Description");
        descriptionField.setPrefRowCount(2);
        descriptionField.setWrapText(true);

        // Distribution editor
        ObservableList<ActionCharacteristicDistributionDTO> distData = FXCollections.observableArrayList();
        if (existing != null && existing.distributions() != null) {
            distData.addAll(existing.distributions());
        }

        TableView<ActionCharacteristicDistributionDTO> distTable = new TableView<>(distData);
        distTable.setPrefHeight(120);
        distTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        var distCodeCol = new TableColumn<ActionCharacteristicDistributionDTO, String>("Characteristic");
        distCodeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().characteristicCode()));
        var distPctCol = new TableColumn<ActionCharacteristicDistributionDTO, Double>("Percentage %");
        distPctCol.setCellValueFactory(cell -> new SimpleDoubleProperty(cell.getValue().percentage()).asObject());
        distTable.getColumns().add(distCodeCol);
        distTable.getColumns().add(distPctCol);

        ComboBox<CharacteristicDTO> distCharacCombo = new ComboBox<>();
        distCharacCombo.getItems().addAll(characteristics);
        distCharacCombo.setPromptText("Characteristic");
        distCharacCombo.setPrefWidth(150);
        distCharacCombo.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(CharacteristicDTO c) { return c == null ? "" : c.code().concat(" - ").concat(c.name()); }
            @Override public CharacteristicDTO fromString(String s) { return null; }
        });

        Spinner<Double> distPctSpinner = new Spinner<>(0.0, 100.0, 50.0, 5.0);
        distPctSpinner.setPrefWidth(80);
        distPctSpinner.setEditable(true);

        Button addDistBtn = getButton(distCharacCombo, distData, distPctSpinner);

        Button removeDistBtn = new Button("Remove");
        removeDistBtn.setDisable(true);
        removeDistBtn.setOnAction(_ -> {
            var sel = distTable.getSelectionModel().getSelectedItem();
            if (sel != null) distData.remove(sel);
        });
        distTable.getSelectionModel().selectedItemProperty().addListener((_, _, n) -> removeDistBtn.setDisable(n == null));

        HBox distAddRow = new HBox(5, distCharacCombo, distPctSpinner, addDistBtn);
        HBox distBtnRow = new HBox(5, removeDistBtn);
        VBox distSection = new VBox(5, distTable, distAddRow, distBtnRow);

        if (existing != null) {
            codeField.setText(existing.code());
            nameField.setText(existing.name());
            skills.stream().filter(s -> s.id().equals(existing.skillId())).findFirst().ifPresent(skillCombo::setValue);
            descriptionField.setText(existing.description());
        }

        grid.add(new Label("Code:"), 0, 0);
        var codeFieldBox = new javafx.scene.layout.VBox(3, codeField, codeErrorLabel);
        grid.add(codeFieldBox, 1, 0);
        grid.add(new Label("Name:"), 0, 1);
        grid.add(nameField, 1, 1);
        grid.add(new Label("Skill:"), 0, 2);
        grid.add(skillCombo, 1, 2);
        grid.add(new Label("Base XP:"), 0, 3);
        grid.add(baseXpSpinner, 1, 3);
        grid.add(new Label("Tier Modifier:"), 0, 4);
        grid.add(tierModSpinner, 1, 4);
        grid.add(new Label("Usage Frequency:"), 0, 5);
        grid.add(usageFreqSpinner, 1, 5);
        grid.add(new Label("Description:"), 0, 6);
        grid.add(descriptionField, 1, 6);
        grid.add(new Label("Distributions:"), 0, 7);
        grid.add(distSection, 1, 7);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().setPrefWidth(700);

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveButtonType);
        Runnable validate = () -> saveButton.setDisable(
                codeField.getText() == null || codeField.getText().trim().isEmpty() ||
                nameField.getText() == null || nameField.getText().trim().isEmpty() ||
                skillCombo.getValue() == null ||
                codeExists.get());
        codeField.textProperty().addListener((_, _, newVal) -> {
            validate.run();
            checkCodeUniqueness(newVal, existingId, codeExists, codeErrorLabel, saveButton, codeField, nameField, skillCombo);
        });
        nameField.textProperty().addListener((_, _, _) -> validate.run());
        skillCombo.valueProperty().addListener((_, _, _) -> validate.run());
        validate.run();

        dialog.setResultConverter(dialogButton -> {
            if (dialogButton == saveButtonType) {
                return SkillActionDTO.builder()
                        .id(existing != null ? existing.id() : null)
                        .code(codeField.getText().trim())
                        .skillId(skillCombo.getValue().id())
                        .name(nameField.getText().trim())
                        .description(descriptionField.getText() != null ? descriptionField.getText().trim() : "")
                        .baseXp(baseXpSpinner.getValue())
                        .tierModifier(tierModSpinner.getValue())
                        .usageFrequency(usageFreqSpinner.getValue())
                        .distributions(List.copyOf(distData))
                        .build();
            }
            return null;
        });

        return dialog;
    }

    private static Button getButton(ComboBox<CharacteristicDTO> distCharacCombo, ObservableList<ActionCharacteristicDistributionDTO> distData, Spinner<Double> distPctSpinner) {
        Button addDistBtn = new Button("Add");
        addDistBtn.setOnAction(_ -> {
            var sel = distCharacCombo.getValue();
            if (sel == null) return;
            boolean exists = distData.stream().anyMatch(d -> d.characteristicId().equals(sel.id()));
            if (exists) return;
            distData.add(ActionCharacteristicDistributionDTO.builder()
                    .characteristicId(sel.id())
                    .characteristicCode(sel.code())
                    .percentage(distPctSpinner.getValue())
                    .build());
        });
        return addDistBtn;
    }

    private void checkCodeUniqueness(String code, Long existingId, AtomicBoolean codeExists, Label codeErrorLabel, 
                                     Button saveButton, TextField codeField, TextField nameField, 
                                     ComboBox<SkillDTO> skillCombo) {
        if (code == null || code.trim().isEmpty()) {
            codeExists.set(false);
            codeErrorLabel.setText("");
            Platform.runLater(() -> saveButton.setDisable(
                    codeField.getText() == null || codeField.getText().trim().isEmpty() ||
                    nameField.getText() == null || nameField.getText().trim().isEmpty() ||
                    skillCombo.getValue() == null ||
                    codeExists.get()
            ));
            return;
        }
        String trimmedCode = code.trim();
        new Thread(() -> {
            boolean exists = skillActionService.existsByCode(trimmedCode, existingId);
            codeExists.set(exists);
            Platform.runLater(() -> {
                if (exists) {
                    codeErrorLabel.setText("Code already exists!");
                } else {
                    codeErrorLabel.setText("");
                }
                saveButton.setDisable(
                        codeField.getText() == null || codeField.getText().trim().isEmpty() ||
                        nameField.getText() == null || nameField.getText().trim().isEmpty() ||
                        skillCombo.getValue() == null ||
                        codeExists.get()
                );
            });
        }).start();
    }

    private void deleteSelected() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        var confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Action");
        confirm.setHeaderText("Delete %s?".formatted(selected.name()));
        confirm.setContentText("This action cannot be undone.");

        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(_ -> {
                    skillActionService.delete(selected.id());
                    refresh();
                });
    }

    private <T> void commitSpinnerOnFocusLoss(Spinner<T> spinner) {
        spinner.focusedProperty().addListener((_, _, newVal) -> {
            if (!newVal) {
                spinner.increment(0);
            }
        });
    }

    @Override
    public void refresh() {
        refreshing = true;
        try {
        actions.clear();
        actions.addAll(skillActionService.findAll());

        var currentSkill = skillFilter.getValue();
        var currentCharacteristicCode = getSelectedCharacteristicCode();

        skillFilter.getItems().clear();
        skillFilter.getItems().add(ALL_SKILLS);
        actions.stream()
                .map(SkillActionDTO::skillName)
                .filter(s -> s != null && !s.isEmpty())
                .distinct()
                .sorted()
                .forEach(skillFilter.getItems()::add);
        skillFilter.setValue(skillFilter.getItems().contains(currentSkill) ? currentSkill : ALL_SKILLS);

        characteristicFilter.getItems().clear();
        characteristicFilter.getItems().add(ALL_CHARACTERISTICS);
        var characteristicsMap = characteristicService.findAll().stream()
                .collect(java.util.stream.Collectors.toMap(
                        CharacteristicDTO::code,
                        c -> c,
                        (c1, _) -> c1
                ));
        characteristicsMap.keySet().stream()
                .filter(c -> c != null && !c.isEmpty())
                .sorted()
                .map(code -> {
                    var c = characteristicsMap.get(code);
                    return c != null ? code.concat(" - ").concat(c.name()) : code;
                })
                .forEach(characteristicFilter.getItems()::add);
 
        var newValue = characteristicFilter.getItems().stream()
                .filter(item -> item.equals(ALL_CHARACTERISTICS) ||
                        (currentCharacteristicCode != null && !currentCharacteristicCode.equals(ALL_CHARACTERISTICS) &&
                                item.startsWith(currentCharacteristicCode.concat(" - "))))
                .findFirst()
                .orElse(ALL_CHARACTERISTICS);
        characteristicFilter.setValue(newValue);

        } finally {
            refreshing = false;
        }
        applyFilters();
    }
}
