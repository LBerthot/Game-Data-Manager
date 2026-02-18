package com.gamedata.ui.dialogs;

import com.gamedata.domain.dto.SkillDTO;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

public class SkillDialog extends Dialog<SkillDTO> {

    private final TextField nameField;
    private final TextArea descriptionField;
    private final ColorPicker colorPicker;
    private final Long existingId;

    public SkillDialog(SkillDTO existing) {
        this.existingId = existing != null ? existing.id() : null;

        setTitle(existing == null ? "Add Skill" : "Edit Skill");
        setHeaderText(existing == null ? "Create a new skill" : "Edit skill: ".concat(existing.name()));

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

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
        colorPicker.setOnAction(e -> colorPreview.setFill(colorPicker.getValue()));
        
        HBox colorBox = new HBox(10, colorPicker, colorPreview);

        if (existing != null) {
            nameField.setText(existing.name());
            descriptionField.setText(existing.description());
            if (existing.color() != null) {
                colorPicker.setValue(Color.web(existing.color()));
                colorPreview.setFill(Color.web(existing.color()));
            }
        }

        grid.add(new Label("Name:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Description:"), 0, 1);
        grid.add(descriptionField, 1, 1);
        grid.add(new Label("Color:"), 0, 2);
        grid.add(colorBox, 1, 2);

        getDialogPane().setContent(grid);

        Button saveButton = (Button) getDialogPane().lookupButton(saveButtonType);
        
        nameField.textProperty().addListener((obs, oldVal, newVal) ->
                saveButton.setDisable(newVal == null || newVal.trim().isEmpty()));
        
        saveButton.setDisable(nameField.getText() == null || nameField.getText().trim().isEmpty());

        setResultConverter(dialogButton -> {
            if (dialogButton == saveButtonType) {
                String colorHex = String.format("#%02X%02X%02X",
                        (int) (colorPicker.getValue().getRed() * 255),
                        (int) (colorPicker.getValue().getGreen() * 255),
                        (int) (colorPicker.getValue().getBlue() * 255));
                return new SkillDTO(
                        existingId,
                        nameField.getText().trim(),
                        descriptionField.getText().trim(),
                        colorHex
                );
            }
            return null;
        });
    }
}
