package com.gamedata.ui.dialogs;

import com.gamedata.domain.dto.ResourceTypeDTO;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;

public class ResourceTypeDialog extends Dialog<ResourceTypeDTO> {
    private final TextField nameField;
    private final TextArea descriptionField;
    private final Spinner<Double> durabilitySpinner;
    private final Spinner<Double> weightSpinner;
    private final Spinner<Double> inflammabilitySpinner;
    private final Spinner<Double> decayRateSpinner;
    private final Long existingId;

    public ResourceTypeDialog(ResourceTypeDTO existing) {
        this.existingId = existing != null ? existing.id() : null;

        setTitle(existing == null ? "Add Resource Type" : "Edit Resource Type");
        setHeaderText(existing == null ? "Create a new resource type" : "Edit: ".concat(existing.name()));

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        nameField = new TextField();
        nameField.setPromptText("Resource type name");
        nameField.setPrefWidth(250);

        descriptionField = new TextArea();
        descriptionField.setPromptText("Description");
        descriptionField.setPrefRowCount(2);
        descriptionField.setWrapText(true);

        durabilitySpinner = createDoubleSpinner(0, 1000, existing != null && existing.durability() != null ? existing.durability() : 0);
        weightSpinner = createDoubleSpinner(0, 1000, existing != null && existing.weight() != null ? existing.weight() : 0);
        inflammabilitySpinner = createDoubleSpinner(0, 100, existing != null && existing.inflammability() != null ? existing.inflammability() : 0);
        decayRateSpinner = createDoubleSpinner(0, 100, existing != null && existing.decayRate() != null ? existing.decayRate() : 0);

        if (existing != null) {
            nameField.setText(existing.name());
            descriptionField.setText(existing.description());
        }

        grid.add(new Label("Name:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Description:"), 0, 1);
        grid.add(descriptionField, 1, 1);
        grid.add(new Label("Durability:"), 0, 2);
        grid.add(durabilitySpinner, 1, 2);
        grid.add(new Label("Weight:"), 0, 3);
        grid.add(weightSpinner, 1, 3);
        grid.add(new Label("Inflammability:"), 0, 4);
        grid.add(inflammabilitySpinner, 1, 4);
        grid.add(new Label("Decay Rate:"), 0, 5);
        grid.add(decayRateSpinner, 1, 5);

        getDialogPane().setContent(grid);

        Button saveButton = (Button) getDialogPane().lookupButton(saveButtonType);

        nameField.textProperty().addListener((obs, oldVal, newVal) ->
                saveButton.setDisable(newVal == null || newVal.trim().isEmpty()));
        
        saveButton.setDisable(nameField.getText() == null || nameField.getText().trim().isEmpty());

        setResultConverter(dialogButton -> {
            if (dialogButton == saveButtonType) {
                return new ResourceTypeDTO(
                        existingId,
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

    private Spinner<Double> createDoubleSpinner(double min, double max, double initial) {
        Spinner<Double> spinner = new Spinner<>(min, max, initial, 0.1);
        spinner.setEditable(true);
        spinner.setPrefWidth(120);
        return spinner;
    }
}
