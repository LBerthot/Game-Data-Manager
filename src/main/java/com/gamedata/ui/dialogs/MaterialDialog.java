package com.gamedata.ui.dialogs;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.MaterialDTO;
import com.gamedata.domain.dto.ResourceTypeDTO;
import com.gamedata.service.MaterialService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.util.StringConverter;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class MaterialDialog extends Dialog<MaterialDTO> {

    private final MaterialService materialService;
    private final TextField codeField;
    private final TextField nameField;
    private final Spinner<Integer> tierSpinner;
    private final ComboBox<ResourceTypeDTO> resourceTypeCombo;
    private final Label codeErrorLabel;
    private final AtomicBoolean codeExists = new AtomicBoolean(false);
    private final Long existingId;

    public MaterialDialog(MaterialDTO existing, List<ResourceTypeDTO> resourceTypes) {
        this.existingId = existing != null ? existing.id() : null;
        this.materialService = SpringContext.getBean(MaterialService.class);

        setTitle(existing == null ? "Add Material" : "Edit Material");
        setHeaderText(existing == null ? "Create a new material" : "Edit: ".concat(existing.name()));

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(12);
        grid.setPadding(new Insets(20));

        codeField = new TextField();
        codeField.setPromptText("Code (e.g. IRON_ORE)");
        codeField.setPrefWidth(200);

        codeErrorLabel = new Label();
        codeErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
        codeErrorLabel.setMinHeight(18);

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
            codeField.setText(existing.code());
            nameField.setText(existing.name());
            if (existing.resourceTypeId() != null) {
                resourceTypes.stream()
                        .filter(rt -> rt.id().equals(existing.resourceTypeId()))
                        .findFirst()
                        .ifPresent(resourceTypeCombo::setValue);
            }
        }

        grid.add(new Label("Code:"), 0, 0);
        var codeFieldBox = new javafx.scene.layout.VBox(3, codeField, codeErrorLabel);
        grid.add(codeFieldBox, 1, 0);
        grid.add(new Label("Name:"), 0, 1);
        grid.add(nameField, 1, 1);
        grid.add(new Label("Tier (1-6):"), 0, 2);
        grid.add(tierSpinner, 1, 2);
        grid.add(new Label("Resource Type:"), 0, 3);
        grid.add(resourceTypeCombo, 1, 3);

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
                ResourceTypeDTO selectedRT = resourceTypeCombo.getValue();
                return new MaterialDTO(
                        existingId,
                        codeField.getText().trim(),
                        nameField.getText().trim(),
                        tierSpinner.getValue(),
                        selectedRT != null ? selectedRT.id() : null,
                        selectedRT != null ? selectedRT.name() : ""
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
            boolean exists = materialService.existsByCode(trimmedCode, existingId);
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
