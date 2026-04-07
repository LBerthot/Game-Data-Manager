package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.AbilityDTO;
import com.gamedata.domain.dto.CharacteristicDTO;
import com.gamedata.domain.dto.SkillDTO;
import com.gamedata.service.AbilityService;
import com.gamedata.service.CharacteristicService;
import com.gamedata.service.SkillService;
import com.gamedata.ui.components.ActionBar;
import com.gamedata.ui.components.TableSortHelper;
import javafx.beans.property.SimpleIntegerProperty;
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

public class AbilityView extends VBox implements RefreshableView {

    private static final String ALL_SKILLS = "All";

    private final AbilityService abilityService;
    private final SkillService skillService;
    private final CharacteristicService characteristicService;
    private final TableView<AbilityDTO> tableView;
    private final ObservableList<AbilityDTO> abilities;
    private final FilteredList<AbilityDTO> filteredAbilities;
    private final SortedList<AbilityDTO> sortedAbilities;
    private final ActionBar actionBar;
    private final ComboBox<String> skillFilter;
    private final ComboBox<String> levelOperator;
    private final Spinner<Integer> levelFilterValue;

    public AbilityView() {
        this.abilityService = SpringContext.getBean(AbilityService.class);
        this.skillService = SpringContext.getBean(SkillService.class);
        this.characteristicService = SpringContext.getBean(CharacteristicService.class);
        this.abilities = FXCollections.observableArrayList();
        this.filteredAbilities = new FilteredList<>(abilities, _ -> true);
        this.sortedAbilities = new SortedList<>(filteredAbilities);

        setPadding(new Insets(20));
        setSpacing(15);

        Label title = new Label("Abilities");
        title.getStyleClass().add("content-header");

        actionBar = new ActionBar();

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
        var searchText = actionBar.getSearchField().getText();
        var skillValue = skillFilter.getValue();
        var lvlOp = levelOperator.getValue();
        var lvlVal = levelFilterValue.getValue();

        filteredAbilities.setPredicate(a -> {
            boolean matchesSearch = searchText == null || searchText.isEmpty() ||
                    a.name().toLowerCase().contains(searchText.toLowerCase()) ||
                    (a.code() != null && a.code().toLowerCase().contains(searchText.toLowerCase())) ||
                    (a.skillName() != null && a.skillName().toLowerCase().contains(searchText.toLowerCase())) ||
                    (a.characteristicName() != null && a.characteristicName().toLowerCase().contains(searchText.toLowerCase())) ||
                    (a.description() != null && a.description().toLowerCase().contains(searchText.toLowerCase()));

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

    private TableView<AbilityDTO> createTableView() {
        TableView<AbilityDTO> table = new TableView<>();
        sortedAbilities.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sortedAbilities);

        var idCol = new TableColumn<AbilityDTO, Long>("ID");
        idCol.setCellValueFactory(cell -> new SimpleLongProperty(cell.getValue().id()).asObject());
        idCol.setPrefWidth(60);

        var codeCol = new TableColumn<AbilityDTO, String>("Code");
        codeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().code()));
        codeCol.setPrefWidth(120);

        var nameCol = new TableColumn<AbilityDTO, String>("Name");
        nameCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().name()));
        nameCol.setPrefWidth(180);

        var linkedToCol = getAbilityDTOStringTableColumn();

        var levelCol = new TableColumn<AbilityDTO, Integer>("Unlock Level");
        levelCol.setCellValueFactory(cell -> new SimpleIntegerProperty(
                cell.getValue().unlockLevel() != null ? cell.getValue().unlockLevel() : 0).asObject());
        levelCol.setPrefWidth(100);

        var effectCol = new TableColumn<AbilityDTO, String>("Effect");
        effectCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().effectDescription()));
        effectCol.setPrefWidth(250);

        table.getColumns().add(idCol);
        table.getColumns().add(codeCol);
        table.getColumns().add(nameCol);
        table.getColumns().add(linkedToCol);
        table.getColumns().add(levelCol);
        table.getColumns().add(effectCol);

        table.getSelectionModel().selectedItemProperty().addListener((_, _, newSel) ->
                actionBar.setSelectionState(newSel != null));

        table.setRowFactory(_ -> {
            var row = new TableRow<AbilityDTO>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) showEditDialog();
            });
            return row;
        });

        TableSortHelper.install(table);
        return table;
    }

    private static TableColumn<AbilityDTO, String> getAbilityDTOStringTableColumn() {
        var linkedToCol = new TableColumn<AbilityDTO, String>("Linked To");
        linkedToCol.setCellValueFactory(cell -> {
            var a = cell.getValue();
            if (a.skillName() != null && !a.skillName().isEmpty()) return new SimpleStringProperty("Skill: ".concat(a.skillName()));
            if (a.characteristicName() != null && !a.characteristicName().isEmpty()) return new SimpleStringProperty("Charac: ".concat(a.characteristicName()));
            return new SimpleStringProperty("");
        });
        linkedToCol.setPrefWidth(180);
        return linkedToCol;
    }

    private void showAddDialog() {
        createAbilityDialog(null, skillService.findAll(), characteristicService.findAll()).showAndWait().ifPresent(dto -> {
            abilityService.create(dto);
            refresh();
        });
    }

    private void showEditDialog() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        createAbilityDialog(selected, skillService.findAll(), characteristicService.findAll()).showAndWait().ifPresent(dto -> {
            abilityService.update(dto);
            refresh();
        });
    }

    private Dialog<AbilityDTO> createAbilityDialog(AbilityDTO existing, List<SkillDTO> skills, List<CharacteristicDTO> characteristics) {
        Long existingId = existing != null ? existing.id() : null;
        AtomicBoolean codeExists = new AtomicBoolean(false);
        
        Dialog<AbilityDTO> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Add Ability" : "Edit Ability");
        dialog.setHeaderText(existing == null ? "Create a new ability" : "Edit ability: ".concat(existing.name()));

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(12);
        grid.setPadding(new Insets(20));

        TextField codeField = new TextField();
        codeField.setPromptText("Code (e.g. FIREBALL)");
        codeField.setPrefWidth(200);

        Label codeErrorLabel = new Label();
        codeErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
        codeErrorLabel.setMinHeight(18);

        TextField nameField = new TextField();
        nameField.setPromptText("Ability name");
        nameField.setPrefWidth(300);

        ComboBox<SkillDTO> skillCombo = new ComboBox<>();
        skillCombo.getItems().add(null);
        skillCombo.getItems().addAll(skills);
        skillCombo.setPrefWidth(300);
        skillCombo.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(SkillDTO s) { return s == null ? "-- None --" : s.code().concat(" - ").concat(s.name()); }
            @Override public SkillDTO fromString(String s) { return null; }
        });

        ComboBox<CharacteristicDTO> characCombo = new ComboBox<>();
        characCombo.getItems().add(null);
        characCombo.getItems().addAll(characteristics);
        characCombo.setPrefWidth(300);
        characCombo.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(CharacteristicDTO c) { return c == null ? "-- None --" : c.code().concat(" - ").concat(c.name()); }
            @Override public CharacteristicDTO fromString(String s) { return null; }
        });

        Spinner<Integer> levelSpinner = new Spinner<>(1, 100, existing != null && existing.unlockLevel() != null ? existing.unlockLevel() : 1, 1);
        levelSpinner.setEditable(true);
        levelSpinner.setPrefWidth(100);

        TextArea descriptionField = new TextArea();
        descriptionField.setPromptText("Description");
        descriptionField.setPrefRowCount(2);
        descriptionField.setWrapText(true);

        TextArea effectField = new TextArea();
        effectField.setPromptText("Effect description");
        effectField.setPrefRowCount(2);
        effectField.setWrapText(true);

        if (existing != null) {
            codeField.setText(existing.code());
            nameField.setText(existing.name());
            if (existing.skillId() != null) {
                skills.stream().filter(s -> s.id().equals(existing.skillId())).findFirst().ifPresent(skillCombo::setValue);
            }
            if (existing.characteristicId() != null) {
                characteristics.stream().filter(c -> c.id().equals(existing.characteristicId())).findFirst().ifPresent(characCombo::setValue);
            }
            descriptionField.setText(existing.description());
            effectField.setText(existing.effectDescription());
        }

        grid.add(new Label("Code:"), 0, 0);
        var codeFieldBox = new javafx.scene.layout.VBox(3, codeField, codeErrorLabel);
        grid.add(codeFieldBox, 1, 0);
        grid.add(new Label("Name:"), 0, 1);
        grid.add(nameField, 1, 1);
        grid.add(new Label("Skill:"), 0, 2);
        grid.add(skillCombo, 1, 2);
        grid.add(new Label("Characteristic:"), 0, 3);
        grid.add(characCombo, 1, 3);
        grid.add(new Label("Unlock Level:"), 0, 4);
        grid.add(levelSpinner, 1, 4);
        grid.add(new Label("Description:"), 0, 5);
        grid.add(descriptionField, 1, 5);
        grid.add(new Label("Effect:"), 0, 6);
        grid.add(effectField, 1, 6);

        Label hint = new Label("Link to a Skill OR a Characteristic (at least one required)");
        hint.setStyle("-fx-font-size: 10px; -fx-text-fill: #888;");
        grid.add(hint, 1, 7);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().setPrefWidth(700);

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveButtonType);
        Runnable validate = () -> saveButton.setDisable(
                codeField.getText() == null || codeField.getText().trim().isEmpty() ||
                nameField.getText() == null || nameField.getText().trim().isEmpty() ||
                (skillCombo.getValue() == null && characCombo.getValue() == null) ||
                codeExists.get());
        codeField.textProperty().addListener((_, _, newVal) -> {
            validate.run();
            checkCodeUniqueness(newVal, existingId, codeExists, codeErrorLabel, saveButton, codeField, nameField, skillCombo, characCombo);
        });
        nameField.textProperty().addListener((_, _, _) -> validate.run());
        skillCombo.valueProperty().addListener((_, _, _) -> validate.run());
        characCombo.valueProperty().addListener((_, _, _) -> validate.run());
        validate.run();

        dialog.setResultConverter(dialogButton -> {
            if (dialogButton == saveButtonType) {
                var selectedSkill = skillCombo.getValue();
                var selectedCharac = characCombo.getValue();
                return AbilityDTO.builder()
                        .id(existing != null ? existing.id() : null)
                        .code(codeField.getText().trim())
                        .skillId(selectedSkill != null ? selectedSkill.id() : null)
                        .skillName(selectedSkill != null ? selectedSkill.name() : "")
                        .characteristicId(selectedCharac != null ? selectedCharac.id() : null)
                        .characteristicName(selectedCharac != null ? selectedCharac.name() : "")
                        .name(nameField.getText().trim())
                        .description(descriptionField.getText() != null ? descriptionField.getText().trim() : "")
                        .unlockLevel(levelSpinner.getValue())
                        .effectDescription(effectField.getText() != null ? effectField.getText().trim() : "")
                        .build();
            }
            return null;
        });

        return dialog;
    }

    private void checkCodeUniqueness(String code, Long existingId, AtomicBoolean codeExists, Label codeErrorLabel, 
                                     Button saveButton, TextField codeField, TextField nameField, 
                                     ComboBox<SkillDTO> skillCombo, ComboBox<CharacteristicDTO> characCombo) {
        if (code == null || code.trim().isEmpty()) {
            codeExists.set(false);
            codeErrorLabel.setText("");
            Platform.runLater(() -> saveButton.setDisable(
                    codeField.getText() == null || codeField.getText().trim().isEmpty() ||
                    nameField.getText() == null || nameField.getText().trim().isEmpty() ||
                    (skillCombo.getValue() == null && characCombo.getValue() == null) ||
                    codeExists.get()
            ));
            return;
        }
        String trimmedCode = code.trim();
        new Thread(() -> {
            boolean exists = abilityService.existsByCode(trimmedCode, existingId);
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
                        (skillCombo.getValue() == null && characCombo.getValue() == null) ||
                        codeExists.get()
                );
            });
        }).start();
    }

    private void deleteSelected() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        var confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Ability");
        confirm.setHeaderText("Delete %s?".formatted(selected.name()));
        confirm.setContentText("This action cannot be undone.");

        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(_ -> {
                    abilityService.delete(selected.id());
                    refresh();
                });
    }

    @Override
    public void refresh() {
        abilities.clear();
        abilities.addAll(abilityService.findAll());

        var currentSkill = skillFilter.getValue();
        skillFilter.getItems().clear();
        skillFilter.getItems().add(ALL_SKILLS);
        abilities.stream()
                .map(AbilityDTO::skillName)
                .filter(s -> s != null && !s.isEmpty())
                .distinct()
                .sorted()
                .forEach(skillFilter.getItems()::add);
        abilities.stream()
                .map(AbilityDTO::characteristicName)
                .filter(s -> s != null && !s.isEmpty())
                .distinct()
                .sorted()
                .forEach(skillFilter.getItems()::add);
        skillFilter.setValue(skillFilter.getItems().contains(currentSkill) ? currentSkill : ALL_SKILLS);
    }
}
