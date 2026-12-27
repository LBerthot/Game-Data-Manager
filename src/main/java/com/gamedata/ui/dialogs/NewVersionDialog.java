package com.gamedata.ui.dialogs;

import com.gamedata.domain.entity.DataVersion;
import com.gamedata.service.DataVersionService;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.util.List;

/**
 * Creation of a version inside the current package: parent choice (defaulting
 * to the latest version — picking an older one is a fork), code and description.
 * Returns the raw inputs; the caller performs the creation so that service
 * errors surface in context.
 */
public class NewVersionDialog extends Dialog<NewVersionDialog.Input> {

    /** Raw creation inputs collected by the dialog. */
    public record Input(Long parentVersionId, String versionCode, String description) {
    }

    public NewVersionDialog(DataVersionService dataVersionService, List<DataVersion> packageVersions, DataVersion defaultParent) {
        setTitle("New Version");
        setHeaderText("Create a new version by copying an existing one");

        ButtonType createButtonType = new ButtonType("Create", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(createButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(12);
        grid.setPadding(new Insets(20));

        ComboBox<DataVersion> parentCombo = new ComboBox<>();
        parentCombo.getItems().setAll(packageVersions);
        parentCombo.setValue(defaultParent);
        parentCombo.setPrefWidth(200);
        parentCombo.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(DataVersion version) {
                return version == null ? "" : version.getVersionCode();
            }

            @Override
            public DataVersion fromString(String string) {
                return null;
            }
        });

        TextField codeField = new TextField();
        codeField.setPromptText("e.g. 1.1");
        codeField.setPrefWidth(150);

        Label codeErrorLabel = new Label();
        codeErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");

        TextArea descriptionField = new TextArea();
        descriptionField.setPromptText("Description (optional)");
        descriptionField.setPrefRowCount(3);
        descriptionField.setWrapText(true);

        grid.addRow(0, new Label("Copy from:"), parentCombo);
        grid.addRow(1, new Label("Code:"), codeField);
        grid.add(codeErrorLabel, 1, 2);
        grid.addRow(3, new Label("Description:"), descriptionField);
        getDialogPane().setContent(grid);

        var createButton = getDialogPane().lookupButton(createButtonType);
        createButton.setDisable(true);

        var packageId = defaultParent.getDataPackage().getId();
        codeField.textProperty().addListener((_, _, text) -> {
            var trimmed = text.trim();
            if (trimmed.isEmpty()) {
                codeErrorLabel.setText("");
                createButton.setDisable(true);
            } else if (dataVersionService.versionCodeExists(packageId, trimmed)) {
                codeErrorLabel.setText("Version ".concat(trimmed).concat(" already exists"));
                createButton.setDisable(true);
            } else {
                codeErrorLabel.setText("");
                createButton.setDisable(false);
            }
        });

        setResultConverter(button -> {
            if (button != createButtonType) {
                return null;
            }
            return new Input(parentCombo.getValue().getId(), codeField.getText().trim(), descriptionField.getText());
        });
    }
}
