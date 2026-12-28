package com.gamedata.ui.dialogs;

import com.gamedata.domain.entity.DataPackage;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.domain.entity.VersionDependency;
import com.gamedata.service.DataVersionService;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Dependency declarations of a version, ordered by priority: removal of the
 * removable ones (the Core layer is protected) and addition of new ones, with
 * service-side validation errors — cycles, duplicates, own package — surfaced
 * inline. Content-wise these declarations are descriptive only in this
 * iteration: rows were copied once at creation.
 */
public class ManageDependenciesDialog extends Dialog<Void> {

    private java.util.List<DataVersion> baseCandidates;

    private final DataVersionService versionService;
    private final DataVersion version;
    private final ListView<VersionDependency> depList = new ListView<>();
    private final ComboBox<DataVersion> candidateCombo = new ComboBox<>();
    private final Label errorLabel = new Label();

    public ManageDependenciesDialog(DataVersionService versionService, DataVersion version) {
        this.versionService = versionService;
        this.version = version;

        setTitle("Dependencies");
        setHeaderText("Dependencies of ".concat(version.getDataPackage().getName())
                .concat(" • ").concat(version.getVersionCode()).concat(" — highest priority first"));
        getDialogPane().getButtonTypes().add(new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE));

        depList.setPrefHeight(160);
        depList.setPrefWidth(380);
        depList.setCellFactory(_ -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(VersionDependency dep, boolean empty) {
                super.updateItem(dep, empty);
                if (empty || dep == null) {
                    setText(null);
                } else {
                    var target = dep.getDependsOnVersion();
                    var text = target.getDataPackage().getCode().concat(" • ").concat(target.getVersionCode());
                    if (dep.getReason() != null && !dep.getReason().isBlank()) {
                        text = text.concat("   — ").concat(dep.getReason());
                    }
                    setText(text);
                }
            }
        });

        Button removeButton = new Button("Remove selected");
        removeButton.getStyleClass().add("button-danger");
        removeButton.setOnAction(_ -> handleRemove());

        // Candidates respect the type layering: a DLC never depends on a mod.
        // Packages already depended upon are filtered out in reload().
        baseCandidates = versionService.findAllWithPackage().stream()
                .filter(v -> !v.getDataPackage().getId().equals(version.getDataPackage().getId()))
                .filter(v -> version.getDataPackage().getType().canDependOn(v.getDataPackage().getType()))
                .toList();
        candidateCombo.setPrefWidth(240);
        candidateCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(DataVersion v) {
                return v == null ? "" : v.getDataPackage().getCode().concat(" • ").concat(v.getVersionCode());
            }

            @Override
            public DataVersion fromString(String string) {
                return null;
            }
        });
        TextField reasonField = new TextField();
        reasonField.setPromptText("Reason (optional)");
        Button addButton = new Button("Add");
        addButton.getStyleClass().addAll("button", "button-primary");
        addButton.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        addButton.setOnAction(_ -> handleAdd(candidateCombo.getValue(), reasonField.getText().trim()));

        errorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
        errorLabel.setWrapText(true);

        var content = new VBox(10,
                depList,
                removeButton,
                new Label("Add dependency:"),
                new HBox(6, candidateCombo, reasonField, addButton),
                errorLabel);
        content.setPadding(new Insets(15));
        getDialogPane().setContent(content);
        getDialogPane().setPrefWidth(640);

        reload();
    }

    private void reload() {
        var dependencies = versionService.findDependencies(version.getId());
        dependencies.sort(java.util.Comparator.comparing(dep -> dep.getPriority() == null ? Integer.MAX_VALUE : dep.getPriority()));
        depList.getItems().setAll(dependencies);

        var dependedPackages = dependencies.stream()
                .map(dep -> dep.getDependsOnVersion().getDataPackage().getId())
                .collect(java.util.stream.Collectors.toSet());
        candidateCombo.getItems().setAll(baseCandidates.stream()
                .filter(v -> !dependedPackages.contains(v.getDataPackage().getId()))
                .toList());
        // Rebuilding the items desynchronises the combo display from its value —
        // reselect explicitly so what you see is what Add will use.
        candidateCombo.getSelectionModel().clearSelection();
        candidateCombo.getSelectionModel().selectFirst();
    }

    private void handleAdd(DataVersion candidate, String reason) {
        if (candidate == null) {
            errorLabel.setText("Pick a version to depend on.");
            return;
        }
        try {
            versionService.addDependency(version.getId(), candidate.getId(), reason.isBlank() ? null : reason);
            errorLabel.setText("");
            reload();
        } catch (Exception ex) {
            errorLabel.setText(ex.getMessage());
        }
    }

    private void handleRemove() {
        var selected = depList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        try {
            versionService.removeDependency(selected.getId());
            errorLabel.setText("");
            reload();
        } catch (Exception ex) {
            errorLabel.setText(ex.getMessage());
        }
    }
}
