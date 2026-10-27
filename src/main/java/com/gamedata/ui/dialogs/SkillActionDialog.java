package com.gamedata.ui.dialogs;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.ActionCharacteristicDistributionDTO;
import com.gamedata.domain.dto.CharacteristicDTO;
import com.gamedata.domain.dto.SkillActionDTO;
import com.gamedata.domain.dto.SkillDTO;
import com.gamedata.domain.entity.SkillAction;
import com.gamedata.service.SkillActionService;
import com.gamedata.ui.components.CodeUniquenessChecker;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;

public class SkillActionDialog extends Dialog<SkillActionDTO> {

    private final SkillActionService skillActionService;
    private final TextField codeField;
    private final TextField nameField;
    private final ComboBox<SkillDTO> skillCombo;
    private final Spinner<Double> baseXpSpinner;
    private final Spinner<Double> tierModSpinner;
    private final Spinner<Integer> usageFreqSpinner;
    private final TextArea descriptionField;
    private final ObservableList<ActionCharacteristicDistributionDTO> distData;
    private final Label codeErrorLabel;
    private CodeUniquenessChecker codeChecker;
    private final Long existingId;

    public SkillActionDialog(SkillActionDTO existing, List<SkillDTO> skills, List<CharacteristicDTO> characteristics) {
        this.existingId = existing != null ? existing.id() : null;
        this.skillActionService = SpringContext.getBean(SkillActionService.class);

        setTitle(existing == null ? "Add Action" : "Edit Action");
        setHeaderText(existing == null ? "Create a new action" : "Edit action: ".concat(existing.name()));

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(12);
        grid.setPadding(new Insets(20));

        codeField = new TextField();
        codeField.setPromptText("Code (e.g. MINE_IRON)");
        codeField.setPrefWidth(200);

        codeErrorLabel = new Label();
        codeErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
        codeErrorLabel.setMinHeight(18);

        nameField = new TextField();
        nameField.setPromptText("Action name");
        nameField.setPrefWidth(300);

        skillCombo = new ComboBox<>();
        skillCombo.getItems().addAll(skills);
        skillCombo.setPrefWidth(300);
        skillCombo.setConverter(new StringConverter<>() {
            @Override public String toString(SkillDTO s) { return s == null ? "" : s.code().concat(" - ").concat(s.name()); }
            @Override public SkillDTO fromString(String s) { return null; }
        });

        baseXpSpinner = new Spinner<>(0.0, 10000.0,
                existing != null && existing.baseXp() != null ? existing.baseXp() : SkillAction.DEFAULT_BASE_XP, 1.0);
        baseXpSpinner.setEditable(true);
        baseXpSpinner.setPrefWidth(120);
        commitSpinnerOnFocusLoss(baseXpSpinner);

        tierModSpinner = new Spinner<>(SkillAction.MIN_TIER_MODIFIER, SkillAction.MAX_TIER_MODIFIER,
                existing != null && existing.tierModifier() != null ? existing.tierModifier() : SkillAction.DEFAULT_TIER_MODIFIER, 0.1);
        tierModSpinner.setEditable(true);
        tierModSpinner.setPrefWidth(120);
        commitSpinnerOnFocusLoss(tierModSpinner);

        usageFreqSpinner = new Spinner<>(1, 5,
                existing != null && existing.usageFrequency() != null ? existing.usageFrequency() : SkillAction.DEFAULT_USAGE_FREQUENCY);
        usageFreqSpinner.setPrefWidth(120);

        descriptionField = new TextArea();
        descriptionField.setPromptText("Description");
        descriptionField.setPrefRowCount(2);
        descriptionField.setWrapText(true);

        distData = FXCollections.observableArrayList();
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
        distCharacCombo.setConverter(new StringConverter<>() {
            @Override public String toString(CharacteristicDTO c) { return c == null ? "" : c.code().concat(" - ").concat(c.name()); }
            @Override public CharacteristicDTO fromString(String s) { return null; }
        });

        Spinner<Double> distPctSpinner = new Spinner<>(0.0, 100.0, 50.0, 5.0);
        distPctSpinner.setPrefWidth(80);
        distPctSpinner.setEditable(true);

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
        var codeFieldBox = new VBox(3, codeField, codeErrorLabel);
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

        getDialogPane().setContent(grid);
        getDialogPane().setPrefWidth(700);

        Button saveButton = (Button) getDialogPane().lookupButton(saveButtonType);
        Runnable validate = () -> saveButton.setDisable(
                codeField.getText() == null || codeField.getText().trim().isEmpty() ||
                nameField.getText() == null || nameField.getText().trim().isEmpty() ||
                skillCombo.getValue() == null ||
                codeChecker.isTaken());
        codeChecker = new CodeUniquenessChecker(skillActionService::existsByCode, existingId, codeErrorLabel, validate);
        codeField.textProperty().addListener((_, _, newVal) -> {
            validate.run();
            codeChecker.check(newVal);
        });
        nameField.textProperty().addListener((_, _, _) -> validate.run());
        skillCombo.valueProperty().addListener((_, _, _) -> validate.run());
        validate.run();

        setResultConverter(dialogButton -> {
            if (dialogButton == saveButtonType) {
                return SkillActionDTO.builder()
                        .id(existingId)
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
    }

    private <T> void commitSpinnerOnFocusLoss(Spinner<T> spinner) {
        spinner.focusedProperty().addListener((_, _, newVal) -> {
            if (!newVal) {
                spinner.increment(0);
            }
        });
    }
}
