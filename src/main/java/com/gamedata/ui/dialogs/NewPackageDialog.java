package com.gamedata.ui.dialogs;

import com.gamedata.domain.entity.DataPackage;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.PackageType;
import com.gamedata.service.DataPackageService;
import com.gamedata.service.DataVersionService;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;

/**
 * Creation of a package with its initial version: identity, type, the mandatory
 * Core base layer (defaulting to the latest Core version) and the ordered list
 * of dependency versions — the first declared wins conflicts, the Core layer is
 * always appended last. Returns the raw inputs; the caller runs the conflict
 * analysis, the confirmation and the creation.
 */
public class NewPackageDialog extends Dialog<NewPackageDialog.Input> {

    /** Raw creation inputs collected by the dialog. */
    public record Input(String code, String name, PackageType type, String description,
                        Long coreVersionId, List<Long> depVersionIds) {
    }

    public NewPackageDialog(DataPackageService packageService, DataVersionService versionService) {
        this(packageService, versionService, null);
    }

    /**
     * @param initial previous inputs to prefill — used when the conflict
     *                confirmation is cancelled so nothing has to be retyped
     */
    public NewPackageDialog(DataPackageService packageService, DataVersionService versionService, Input initial) {
        setTitle("New Package");
        setHeaderText("Create a package — its first version copies the dependency contents");

        ButtonType createButtonType = new ButtonType("Create", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(createButtonType, ButtonType.CANCEL);

        var allVersions = versionService.findAllWithPackage();
        var coreVersions = allVersions.stream()
                .filter(v -> DataPackage.CORE_CODE.equals(v.getDataPackage().getCode()))
                .toList();
        var modVersions = allVersions.stream()
                .filter(v -> !DataPackage.CORE_CODE.equals(v.getDataPackage().getCode()))
                .toList();

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(12);
        grid.setPadding(new Insets(20));
        var labelColumn = new javafx.scene.layout.ColumnConstraints();
        labelColumn.setMinWidth(javafx.scene.layout.Region.USE_COMPUTED_SIZE);
        labelColumn.setHgrow(javafx.scene.layout.Priority.NEVER);
        var fieldColumn = new javafx.scene.layout.ColumnConstraints();
        fieldColumn.setHgrow(javafx.scene.layout.Priority.ALWAYS);
        fieldColumn.setFillWidth(true);
        grid.getColumnConstraints().addAll(labelColumn, fieldColumn);

        TextField codeField = new TextField();
        codeField.setPromptText("e.g. MYPACK");
        codeField.setPrefWidth(150);
        Label codeErrorLabel = new Label();
        codeErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");

        TextField nameField = new TextField();
        nameField.setPromptText("Display name");

        ComboBox<PackageType> typeCombo = new ComboBox<>();
        typeCombo.getItems().setAll(PackageType.MOD, PackageType.DLC);
        typeCombo.setValue(PackageType.MOD);

        TextArea descriptionField = new TextArea();
        descriptionField.setPromptText("Description (optional)");
        descriptionField.setPrefRowCount(2);
        descriptionField.setWrapText(true);
        descriptionField.setPrefWidth(420);

        ComboBox<DataVersion> coreCombo = new ComboBox<>();
        coreCombo.getItems().setAll(coreVersions);
        coreCombo.setValue(coreVersions.isEmpty() ? null : coreVersions.getFirst());
        coreCombo.setConverter(versionConverter());

        // Ordered dependency picker: candidates on top, the priority list below.
        // The type layering filters them: a DLC never depends on a mod.
        ListView<DataVersion> depList = new ListView<>();
        ComboBox<DataVersion> candidateCombo = new ComboBox<>();
        candidateCombo.setConverter(versionConverter());
        candidateCombo.setPrefWidth(220);
        Runnable refreshCandidates = () -> {
            var listedPackages = depList.getItems().stream()
                    .map(v -> v.getDataPackage().getId())
                    .collect(java.util.stream.Collectors.toSet());
            candidateCombo.getItems().setAll(modVersions.stream()
                    .filter(v -> typeCombo.getValue().canDependOn(v.getDataPackage().getType()))
                    .filter(v -> !listedPackages.contains(v.getDataPackage().getId()))
                    .toList());
            // Rebuilding the items desynchronises the combo display from its value —
            // reselect explicitly so what you see is what Add will use.
            candidateCombo.getSelectionModel().clearSelection();
            candidateCombo.getSelectionModel().selectFirst();
        };
        Button addButton = new Button("Add ↓");
        refreshCandidates.run();
        typeCombo.valueProperty().addListener((_, _, _) -> {
            var invalid = depList.getItems().stream()
                    .filter(v -> !typeCombo.getValue().canDependOn(v.getDataPackage().getType()))
                    .toList();
            depList.getItems().removeAll(invalid);
            refreshCandidates.run();
        });
        depList.setPrefHeight(110);
        depList.setCellFactory(_ -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(DataVersion version, boolean empty) {
                super.updateItem(version, empty);
                setText(empty || version == null ? null
                        : version.getDataPackage().getCode().concat(" • ").concat(version.getVersionCode()));
            }
        });
        Button upButton = new Button("↑");
        Button downButton = new Button("↓");
        Button removeButton = new Button("Remove");
        Label priorityHint = new Label("First declared = highest priority. The Core layer is always added last.");
        priorityHint.setStyle("-fx-font-size: 11px; -fx-text-fill: #888;");

        addButton.setOnAction(_ -> {
            var candidate = candidateCombo.getValue();
            if (candidate != null && !depList.getItems().contains(candidate)) {
                depList.getItems().add(candidate);
                refreshCandidates.run();
            }
        });
        upButton.setOnAction(_ -> move(depList, -1));
        downButton.setOnAction(_ -> move(depList, 1));
        removeButton.setOnAction(_ -> {
            var selected = depList.getSelectionModel().getSelectedItem();
            if (selected != null) {
                depList.getItems().remove(selected);
                refreshCandidates.run();
            }
        });

        int row = 0;
        grid.addRow(row++, new Label("Code:"), codeField);
        grid.add(codeErrorLabel, 1, row++);
        grid.addRow(row++, new Label("Name:"), nameField);
        grid.addRow(row++, new Label("Type:"), typeCombo);
        grid.addRow(row++, new Label("Description:"), descriptionField);
        grid.addRow(row++, new Label("Core base:"), coreCombo);
        grid.addRow(row++, new Label("Dependencies:"), new HBox(6, candidateCombo, addButton));
        grid.add(depList, 1, row++);
        grid.add(new HBox(6, upButton, downButton, removeButton), 1, row++);
        grid.add(priorityHint, 1, row);
        getDialogPane().setContent(new VBox(grid));
        getDialogPane().setPrefWidth(620);

        if (initial != null) {
            codeField.setText(initial.code());
            nameField.setText(initial.name());
            typeCombo.setValue(initial.type());
            descriptionField.setText(initial.description());
            coreVersions.stream().filter(v -> v.getId().equals(initial.coreVersionId())).findFirst()
                    .ifPresent(coreCombo::setValue);
            initial.depVersionIds().forEach(id -> allVersions.stream().filter(v -> v.getId().equals(id)).findFirst()
                    .ifPresent(depList.getItems()::add));
            refreshCandidates.run();
        }

        var createButton = getDialogPane().lookupButton(createButtonType);
        createButton.setDisable(true);

        Runnable validate = () -> {
            var code = codeField.getText().trim();
            String error = null;
            if (code.isEmpty()) {
                error = "Code is required";
            } else if (packageService.codeExists(code)) {
                error = "This code is already taken";
            } else if (nameField.getText().trim().isEmpty()) {
                error = "Name is required";
            } else if (coreCombo.getValue() == null) {
                error = "The Core base layer is mandatory";
            }
            codeErrorLabel.setText(error == null ? "" : error);
            createButton.setDisable(error != null);
        };
        codeField.textProperty().addListener((_, _, _) -> validate.run());
        nameField.textProperty().addListener((_, _, _) -> validate.run());
        coreCombo.valueProperty().addListener((_, _, _) -> validate.run());
        validate.run();

        setResultConverter(button -> {
            if (button != createButtonType) {
                return null;
            }
            return new Input(codeField.getText().trim(), nameField.getText().trim(), typeCombo.getValue(),
                    descriptionField.getText().trim(), coreCombo.getValue().getId(),
                    depList.getItems().stream().map(DataVersion::getId).toList());
        });
    }

    private static void move(ListView<DataVersion> list, int delta) {
        int index = list.getSelectionModel().getSelectedIndex();
        int target = index + delta;
        if (index < 0 || target < 0 || target >= list.getItems().size()) {
            return;
        }
        var item = list.getItems().remove(index);
        list.getItems().add(target, item);
        list.getSelectionModel().select(target);
    }

    private static StringConverter<DataVersion> versionConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(DataVersion version) {
                return version == null ? ""
                        : version.getDataPackage().getCode().concat(" • ").concat(version.getVersionCode());
            }

            @Override
            public DataVersion fromString(String string) {
                return null;
            }
        };
    }
}
