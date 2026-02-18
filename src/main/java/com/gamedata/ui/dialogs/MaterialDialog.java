package com.gamedata.ui.dialogs;

import com.gamedata.domain.dto.MaterialDTO;
import com.gamedata.domain.dto.ResourceTypeDTO;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.util.StringConverter;

import java.util.List;

public class MaterialDialog extends Dialog<MaterialDTO> {

    private final TextField nameField;
    private final Spinner<Integer> tierSpinner;
    private final ComboBox<ResourceTypeDTO> resourceTypeCombo;
    private final Long existingId;

    public MaterialDialog(MaterialDTO existing, List<ResourceTypeDTO> resourceTypes) {
        this.existingId = existing != null ? existing.id() : null;

        setTitle(existing == null ? "Add Material" : "Edit Material");
        setHeaderText(existing == null ? "Create a new material" : "Edit: ".concat(existing.name()));

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        nameField = new TextField();
        nameField.setPromptText("Material name");
        nameField.setPrefWidth(250);

        tierSpinner = new Spinner<>(1, 6, existing != null ? existing.tier() : 1);
        tierSpinner.setEditable(true);
        tierSpinner.setPrefWidth(100);

        resourceTypeCombo = new ComboBox<>();
        resourceTypeCombo.getItems().add(null);
        resourceTypeCombo.getItems().addAll(resourceTypes);
        resourceTypeCombo.setPrefWidth(250);
        resourceTypeCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(ResourceTypeDTO rt) {
                return rt == null ? "-- None --" : rt.name();
            }

            @Override
            public ResourceTypeDTO fromString(String s) {
                return null;
            }
        });

        if (existing != null) {
            nameField.setText(existing.name());
            if (existing.resourceTypeId() != null) {
                resourceTypes.stream()
                        .filter(rt -> rt.id().equals(existing.resourceTypeId()))
                        .findFirst()
                        .ifPresent(resourceTypeCombo::setValue);
            }
        }

        grid.add(new Label("Name:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Tier (1-6):"), 0, 1);
        grid.add(tierSpinner, 1, 1);
        grid.add(new Label("Resource Type:"), 0, 2);
        grid.add(resourceTypeCombo, 1, 2);

        getDialogPane().setContent(grid);

        Button saveButton = (Button) getDialogPane().lookupButton(saveButtonType);

        nameField.textProperty().addListener((obs, oldVal, newVal) ->
                saveButton.setDisable(newVal == null || newVal.trim().isEmpty()));
        
        saveButton.setDisable(nameField.getText() == null || nameField.getText().trim().isEmpty());

        setResultConverter(dialogButton -> {
            if (dialogButton == saveButtonType) {
                ResourceTypeDTO selectedRT = resourceTypeCombo.getValue();
                return new MaterialDTO(
                        existingId,
                        nameField.getText().trim(),
                        tierSpinner.getValue(),
                        selectedRT != null ? selectedRT.id() : null,
                        selectedRT != null ? selectedRT.name() : ""
                );
            }
            return null;
        });
    }
}
