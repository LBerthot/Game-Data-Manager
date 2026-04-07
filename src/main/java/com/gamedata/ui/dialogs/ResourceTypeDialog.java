package com.gamedata.ui.dialogs;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.ResourceTypeDTO;
import com.gamedata.service.ResourceTypeService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;

import java.util.concurrent.atomic.AtomicBoolean;

public class ResourceTypeDialog extends Dialog<ResourceTypeDTO> {
    private final ResourceTypeService resourceTypeService;
    private final TextField codeField;
    private final TextField nameField;
    private final TextArea descriptionField;
    private final Spinner<Double> durabilitySpinner;
    private final Spinner<Double> weightSpinner;
    private final Spinner<Double> inflammabilitySpinner;
    private final Spinner<Double> decayRateSpinner;
    private final Label codeErrorLabel;
    private final AtomicBoolean codeExists = new AtomicBoolean(false);
    private final Long existingId;

    public ResourceTypeDialog(ResourceTypeDTO existing) {
        this.existingId = existing != null ? existing.id() : null;
        this.resourceTypeService = SpringContext.getBean(ResourceTypeService.class);

        setTitle(existing == null ? "Add Resource Type" : "Edit Resource Type");
        setHeaderText(existing == null ? "Create a new resource type" : "Edit: ".concat(existing.name()));

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(12);
        grid.setPadding(new Insets(20));

        codeField = new TextField();
        codeField.setPromptText("Code (e.g. METAL)");
        codeField.setPrefWidth(200);

        codeErrorLabel = new Label();
        codeErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
        codeErrorLabel.setMinHeight(18);

        nameField = new TextField();
        nameField.setPromptText("Resource type name");
        nameField.setPrefWidth(250);

        descriptionField = new TextArea();
        descriptionField.setPromptText("Description");
        descriptionField.setPrefRowCount(2);
        descriptionField.setWrapText(true);

        durabilitySpinner = createDoubleSpinner(1000, existing != null && existing.durability() != null ? existing.durability() : 0);
        weightSpinner = createDoubleSpinner(1000, existing != null && existing.weight() != null ? existing.weight() : 0);
        inflammabilitySpinner = createDoubleSpinner(100, existing != null && existing.inflammability() != null ? existing.inflammability() : 0);
        decayRateSpinner = createDoubleSpinner(100, existing != null && existing.decayRate() != null ? existing.decayRate() : 0);

        if (existing != null) {
            codeField.setText(existing.code());
            nameField.setText(existing.name());
            descriptionField.setText(existing.description());
        }

        grid.add(new Label("Code:"), 0, 0);
        var codeFieldBox = new javafx.scene.layout.VBox(3, codeField, codeErrorLabel);
        grid.add(codeFieldBox, 1, 0);
        grid.add(new Label("Name:"), 0, 1);
        grid.add(nameField, 1, 1);
        grid.add(new Label("Description:"), 0, 2);
        grid.add(descriptionField, 1, 2);
        grid.add(new Label("Durability:"), 0, 3);
        grid.add(durabilitySpinner, 1, 3);
        grid.add(new Label("Weight:"), 0, 4);
        grid.add(weightSpinner, 1, 4);
        grid.add(new Label("Inflammability:"), 0, 5);
        grid.add(inflammabilitySpinner, 1, 5);
        grid.add(new Label("Decay Rate:"), 0, 6);
        grid.add(decayRateSpinner, 1, 6);

        getDialogPane().setContent(grid);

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
                return new ResourceTypeDTO(
                        existingId,
                        codeField.getText().trim(),
                        nameField.getText().trim(),
                        descriptionField.getText().trim(),
                        durabilitySpinner.getValue(),
                        weightSpinner.getValue(),
                        inflammabilitySpinner.getValue(),
                        decayRateSpinner.getValue(),
                        0
                );
            }
            return null;
        });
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
            boolean exists = resourceTypeService.existsByCode(trimmedCode, existingId);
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

    private Spinner<Double> createDoubleSpinner(double max, double initial) {
        Spinner<Double> spinner = new Spinner<>(0, max, initial, 0.1);
        spinner.setEditable(true);
        spinner.setPrefWidth(120);
        return spinner;
    }
}
