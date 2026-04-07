package com.gamedata.ui.dialogs;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.CharacteristicDTO;
import com.gamedata.domain.dto.SkillCharacteristicLinkDTO;
import com.gamedata.domain.dto.SkillDTO;
import com.gamedata.domain.entity.SkillCategory;
import com.gamedata.service.CharacteristicService;
import com.gamedata.service.SkillService;
import javafx.application.Platform;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class SkillDialog extends Dialog<SkillDTO> {

    private final SkillService skillService;
    private final TextField codeField;
    private final TextField nameField;
    private final TextArea descriptionField;
    private final ColorPicker colorPicker;
    private final ComboBox<SkillCategory> categoryCombo;
    private final ObservableList<SkillCharacteristicLinkDTO> linkData;
    private final Label codeErrorLabel;
    private final AtomicBoolean codeExists = new AtomicBoolean(false);
    private final Long existingId;

    public SkillDialog(SkillDTO existing) {
        this.existingId = existing != null ? existing.id() : null;
        this.linkData = FXCollections.observableArrayList();
        this.skillService = SpringContext.getBean(SkillService.class);

        setTitle(existing == null ? "Add Skill" : "Edit Skill");
        setHeaderText(existing == null ? "Create a new skill" : "Edit skill: ".concat(existing.name()));

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(12);
        grid.setPadding(new Insets(20));

        codeField = new TextField();
        codeField.setPromptText("Code (e.g. MINING)");
        codeField.setPrefWidth(150);

        codeErrorLabel = new Label();
        codeErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
        codeErrorLabel.setMinHeight(18);

        nameField = new TextField();
        nameField.setPromptText("Skill name");
        nameField.setPrefWidth(300);

        descriptionField = new TextArea();
        descriptionField.setPromptText("Description");
        descriptionField.setPrefRowCount(3);
        descriptionField.setWrapText(true);

        colorPicker = new ColorPicker(Color.web("#3498db"));
        colorPicker.setPrefWidth(150);

        Rectangle colorPreview = new Rectangle(30, 30);
        colorPreview.setFill(colorPicker.getValue());
        colorPreview.setArcWidth(5);
        colorPreview.setArcHeight(5);
        colorPicker.setOnAction(_ -> colorPreview.setFill(colorPicker.getValue()));

        HBox colorBox = new HBox(10, colorPicker, colorPreview);

        categoryCombo = new ComboBox<>();
        categoryCombo.getItems().add(null);
        categoryCombo.getItems().addAll(SkillCategory.values());
        categoryCombo.setPromptText("Select category");
        categoryCombo.setPrefWidth(200);

        var characteristicsSection = createCharacteristicsSection();

        if (existing != null) {
            codeField.setText(existing.code());
            nameField.setText(existing.name());
            descriptionField.setText(existing.description());
            if (existing.color() != null) {
                colorPicker.setValue(Color.web(existing.color()));
                colorPreview.setFill(Color.web(existing.color()));
            }
            if (existing.category() != null) {
                try {
                    categoryCombo.setValue(SkillCategory.valueOf(existing.category()));
                } catch (IllegalArgumentException _) {
                    // ignore invalid category
                }
            }
            if (existing.characteristicLinks() != null) {
                linkData.addAll(existing.characteristicLinks());
            }
        }

        grid.add(new Label("Code:"), 0, 0);
        var codeFieldBox = new javafx.scene.layout.VBox(3, codeField, codeErrorLabel);
        grid.add(codeFieldBox, 1, 0);
        grid.add(new Label("Name:"), 0, 1);
        grid.add(nameField, 1, 1);
        grid.add(new Label("Category:"), 0, 2);
        grid.add(categoryCombo, 1, 2);
        grid.add(new Label("Description:"), 0, 3);
        grid.add(descriptionField, 1, 3);
        grid.add(new Label("Color:"), 0, 4);
        grid.add(colorBox, 1, 4);
        grid.add(new Label("Characteristics:"), 0, 5);
        grid.add(characteristicsSection, 1, 5);

        getDialogPane().setContent(grid);
        getDialogPane().setPrefWidth(700);

        Button saveButton = (Button) getDialogPane().lookupButton(saveButtonType);

        Runnable updateSaveState = () -> {
            var code = codeField.getText();
            var name = nameField.getText();
            saveButton.setDisable(
                    code == null || code.trim().isEmpty() ||
                    name == null || name.trim().isEmpty() ||
                    codeExists.get()
            );
        };
        codeField.textProperty().addListener((_, _, newVal) -> {
            updateSaveState.run();
            checkCodeUniqueness(newVal, saveButton);
        });
        nameField.textProperty().addListener((_, _, _) -> updateSaveState.run());
        updateSaveState.run();

        setResultConverter(dialogButton -> {
            if (dialogButton == saveButtonType) {
                String colorHex = String.format("#%02X%02X%02X",
                        (int) (colorPicker.getValue().getRed() * 255),
                        (int) (colorPicker.getValue().getGreen() * 255),
                        (int) (colorPicker.getValue().getBlue() * 255));
                var selectedCategory = categoryCombo.getValue();
                return SkillDTO.builder()
                        .id(existingId)
                        .code(codeField.getText().trim())
                        .name(nameField.getText().trim())
                        .description(descriptionField.getText().trim())
                        .color(colorHex)
                        .category(selectedCategory != null ? selectedCategory.name() : null)
                        .characteristicLinks(List.copyOf(linkData))
                        .build();
            }
            return null;
        });
    }

    private VBox createCharacteristicsSection() {
        var characteristicService = SpringContext.getBean(CharacteristicService.class);
        var allCharacteristics = characteristicService.findAll();

        TableView<SkillCharacteristicLinkDTO> linkTable = new TableView<>(linkData);
        linkTable.setPrefHeight(120);
        linkTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        var codeCol = new TableColumn<SkillCharacteristicLinkDTO, String>("Code");
        codeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().characteristicCode()));
        codeCol.setPrefWidth(60);

        var nameCol = new TableColumn<SkillCharacteristicLinkDTO, String>("Name");
        nameCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().characteristicName()));
        nameCol.setPrefWidth(120);

        var weightCol = new TableColumn<SkillCharacteristicLinkDTO, Double>("Weight %");
        weightCol.setCellValueFactory(cell -> new SimpleDoubleProperty(cell.getValue().weight()).asObject());
        weightCol.setPrefWidth(80);

        linkTable.getColumns().add(codeCol);
        linkTable.getColumns().add(nameCol);
        linkTable.getColumns().add(weightCol);

        ComboBox<CharacteristicDTO> characCombo = new ComboBox<>();
        characCombo.getItems().addAll(allCharacteristics);
        characCombo.setPromptText("Select characteristic");
        characCombo.setCellFactory(_ -> new ListCell<>() {
            @Override
            protected void updateItem(CharacteristicDTO item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : "%s - %s".formatted(item.code(), item.name()));
            }
        });
        characCombo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(CharacteristicDTO item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : "%s - %s".formatted(item.code(), item.name()));
            }
        });

        Spinner<Double> weightSpinner = new Spinner<>(0.0, 100.0, 50.0, 5.0);
        weightSpinner.setPrefWidth(80);
        weightSpinner.setEditable(true);

        Button addBtn = getButton(characCombo, weightSpinner);

        Button removeBtn = new Button("Remove");
        removeBtn.setDisable(true);
        removeBtn.setOnAction(_ -> {
            var selected = linkTable.getSelectionModel().getSelectedItem();
            if (selected != null) linkData.remove(selected);
        });

        linkTable.getSelectionModel().selectedItemProperty().addListener((_, _, newSel) ->
                removeBtn.setDisable(newSel == null));

        HBox addRow = new HBox(5, characCombo, weightSpinner, addBtn);
        addRow.setAlignment(Pos.CENTER_LEFT);

        HBox buttonRow = new HBox(5, removeBtn);
        buttonRow.setAlignment(Pos.CENTER_LEFT);

        return new VBox(5, linkTable, addRow, buttonRow);
    }

    private Button getButton(ComboBox<CharacteristicDTO> characCombo, Spinner<Double> weightSpinner) {
        Button addBtn = new Button("Add");
        addBtn.setOnAction(_ -> {
            var selected = characCombo.getValue();
            if (selected == null) {
                new Alert(Alert.AlertType.WARNING, "Please select a characteristic first", ButtonType.OK).showAndWait();
                return;
            }
            boolean alreadyLinked = linkData.stream()
                    .anyMatch(l -> l.characteristicId().equals(selected.id()));
            if (alreadyLinked) {
                new Alert(Alert.AlertType.WARNING, "Characteristic '%s' is already linked to this skill".formatted(selected.code()), ButtonType.OK).showAndWait();
                return;
            }

            linkData.add(SkillCharacteristicLinkDTO.builder()
                    .characteristicId(selected.id())
                    .characteristicCode(selected.code())
                    .characteristicName(selected.name())
                    .weight(weightSpinner.getValue())
                    .build());
        });
        return addBtn;
    }

    private void checkCodeUniqueness(String code, Button saveButton) {
        if (code == null || code.trim().isEmpty()) {
            codeExists.set(false);
            codeErrorLabel.setText("");
            Platform.runLater(() -> saveButton.setDisable(
                    codeField.getText() == null || codeField.getText().trim().isEmpty() ||
                    nameField.getText() == null || nameField.getText().trim().isEmpty() ||
                    codeExists.get()
            ));
            return;
        }
        String trimmedCode = code.trim();
        new Thread(() -> {
            boolean exists = skillService.existsByCode(trimmedCode, existingId);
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
                        codeExists.get()
                );
            });
        }).start();
    }
}
