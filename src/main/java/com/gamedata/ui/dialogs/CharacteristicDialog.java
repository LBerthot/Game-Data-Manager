package com.gamedata.ui.dialogs;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.CharacteristicDTO;
import com.gamedata.service.CharacteristicService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

import java.util.concurrent.atomic.AtomicBoolean;

public class CharacteristicDialog extends Dialog<CharacteristicDTO> {

    private final CharacteristicService characteristicService;
    private final TextField codeField;
    private final TextField nameField;
    private final TextArea descriptionField;
    private final ColorPicker colorPicker;
    private final Label codeErrorLabel;
    private final AtomicBoolean codeExists = new AtomicBoolean(false);
    private final Long existingId;

    public CharacteristicDialog(CharacteristicDTO existing) {
        this.existingId = existing != null ? existing.id() : null;
        this.characteristicService = SpringContext.getBean(CharacteristicService.class);

        setTitle(existing == null ? "Add Characteristic" : "Edit Characteristic");
        setHeaderText(existing == null ? "Create a new characteristic" : "Edit characteristic: ".concat(existing.name()));

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(12);
        grid.setPadding(new Insets(20));

        codeField = new TextField();
        codeField.setPromptText("Code (2-4 letters, ex: FOR)");
        codeField.setPrefWidth(150);
        codeField.setTextFormatter(new TextFormatter<>(change -> {
            var newText = change.getControlNewText();
            if (newText.length() > 4 || !newText.matches("[A-Za-z]*")) return null;
            return change;
        }));

        codeErrorLabel = new Label();
        codeErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
        codeErrorLabel.setMinHeight(18);

        nameField = new TextField();
        nameField.setPromptText("Characteristic name");
        nameField.setPrefWidth(300);

        descriptionField = new TextArea();
        descriptionField.setPromptText("Description");
        descriptionField.setPrefRowCount(3);
        descriptionField.setWrapText(true);

        colorPicker = new ColorPicker(Color.web("#e74c3c"));
        colorPicker.setPrefWidth(150);

        Rectangle colorPreview = new Rectangle(30, 30);
        colorPreview.setFill(colorPicker.getValue());
        colorPreview.setArcWidth(5);
        colorPreview.setArcHeight(5);
        colorPicker.setOnAction(_ -> colorPreview.setFill(colorPicker.getValue()));

        HBox colorBox = new HBox(10, colorPicker, colorPreview);

        if (existing != null) {
            codeField.setText(existing.code());
            nameField.setText(existing.name());
            descriptionField.setText(existing.description());
            if (existing.color() != null) {
                colorPicker.setValue(Color.web(existing.color()));
                colorPreview.setFill(Color.web(existing.color()));
            }
        }

        grid.add(new Label("Code:"), 0, 0);
        var codeFieldBox = new javafx.scene.layout.VBox(3, codeField, codeErrorLabel);
        grid.add(codeFieldBox, 1, 0);
        grid.add(new Label("Name:"), 0, 1);
        grid.add(nameField, 1, 1);
        grid.add(new Label("Description:"), 0, 2);
        grid.add(descriptionField, 1, 2);
        grid.add(new Label("Color:"), 0, 3);
        grid.add(colorBox, 1, 3);

        getDialogPane().setContent(grid);
        getDialogPane().setPrefWidth(700);

        Button saveButton = (Button) getDialogPane().lookupButton(saveButtonType);

        Runnable updateSaveState = () -> {
            var code = codeField.getText();
            var name = nameField.getText();
            saveButton.setDisable(
                    code == null || code.trim().length() < 2 ||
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
                return new CharacteristicDTO(
                        existingId,
                        codeField.getText().trim().toUpperCase(),
                        nameField.getText().trim(),
                        descriptionField.getText().trim(),
                        colorHex,
                        0, 0, 0
                );
            }
            return null;
        });
    }

    private void checkCodeUniqueness(String code, Button saveButton) {
        if (code == null || code.trim().length() < 2) {
            codeExists.set(false);
            codeErrorLabel.setText("");
            Platform.runLater(() -> saveButton.setDisable(
                    codeField.getText() == null || codeField.getText().trim().length() < 2 ||
                    nameField.getText() == null || nameField.getText().trim().isEmpty() ||
                    codeExists.get()
            ));
            return;
        }
        String trimmedCode = code.trim();
        new Thread(() -> {
            boolean exists = characteristicService.existsByCode(trimmedCode, existingId);
            codeExists.set(exists);
            Platform.runLater(() -> {
                if (exists) {
                    codeErrorLabel.setText("Code already exists!");
                } else {
                    codeErrorLabel.setText("");
                }
                saveButton.setDisable(
                        codeField.getText() == null || codeField.getText().trim().length() < 2 ||
                        nameField.getText() == null || nameField.getText().trim().isEmpty() ||
                        codeExists.get()
                );
            });
        }).start();
    }
}
