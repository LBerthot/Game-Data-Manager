package com.gamedata.ui.dialogs;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.AbilityDTO;
import com.gamedata.domain.dto.CharacteristicDTO;
import com.gamedata.domain.dto.SkillDTO;
import com.gamedata.service.AbilityService;
import com.gamedata.ui.components.CodeUniquenessChecker;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;

public class AbilityDialog extends Dialog<AbilityDTO> {

    private final AbilityService abilityService;
    private final TextField codeField;
    private final TextField nameField;
    private final ComboBox<SkillDTO> skillCombo;
    private final ComboBox<CharacteristicDTO> characCombo;
    private final Spinner<Integer> levelSpinner;
    private final TextArea descriptionField;
    private final TextArea effectField;
    private final Label codeErrorLabel;
    private CodeUniquenessChecker codeChecker;
    private final Long existingId;

    public AbilityDialog(AbilityDTO existing, List<SkillDTO> skills, List<CharacteristicDTO> characteristics) {
        this.existingId = existing != null ? existing.id() : null;
        this.abilityService = SpringContext.getBean(AbilityService.class);

        setTitle(existing == null ? "Add Ability" : "Edit Ability");
        setHeaderText(existing == null ? "Create a new ability" : "Edit ability: ".concat(existing.name()));

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(12);
        grid.setPadding(new Insets(20));

        codeField = new TextField();
        codeField.setPromptText("Code (e.g. FIREBALL)");
        codeField.setPrefWidth(200);

        codeErrorLabel = new Label();
        codeErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
        codeErrorLabel.setMinHeight(18);

        nameField = new TextField();
        nameField.setPromptText("Ability name");
        nameField.setPrefWidth(300);

        skillCombo = new ComboBox<>();
        skillCombo.getItems().add(null);
        skillCombo.getItems().addAll(skills);
        skillCombo.setPrefWidth(300);
        skillCombo.setConverter(new StringConverter<>() {
            @Override public String toString(SkillDTO s) { return s == null ? "-- None --" : s.code().concat(" - ").concat(s.name()); }
            @Override public SkillDTO fromString(String s) { return null; }
        });

        characCombo = new ComboBox<>();
        characCombo.getItems().add(null);
        characCombo.getItems().addAll(characteristics);
        characCombo.setPrefWidth(300);
        characCombo.setConverter(new StringConverter<>() {
            @Override public String toString(CharacteristicDTO c) { return c == null ? "-- None --" : c.code().concat(" - ").concat(c.name()); }
            @Override public CharacteristicDTO fromString(String s) { return null; }
        });

        levelSpinner = new Spinner<>(1, 100, existing != null && existing.unlockLevel() != null ? existing.unlockLevel() : 1, 1);
        levelSpinner.setEditable(true);
        levelSpinner.setPrefWidth(100);

        descriptionField = new TextArea();
        descriptionField.setPromptText("Description");
        descriptionField.setPrefRowCount(2);
        descriptionField.setWrapText(true);

        effectField = new TextArea();
        effectField.setPromptText("Effect description");
        effectField.setPrefRowCount(2);
        effectField.setWrapText(true);

        if (existing != null) {
            codeField.setText(existing.code());
            nameField.setText(existing.name());
            if (existing.skillId() != null) {
                skills.stream().filter(s -> s.id().equals(existing.skillId())).findFirst().ifPresent(skillCombo::setValue);
            }
            if (existing.characteristicId() != null) {
                characteristics.stream().filter(c -> c.id().equals(existing.characteristicId())).findFirst().ifPresent(characCombo::setValue);
            }
            descriptionField.setText(existing.description());
            effectField.setText(existing.effectDescription());
        }

        grid.add(new Label("Code:"), 0, 0);
        var codeFieldBox = new VBox(3, codeField, codeErrorLabel);
        grid.add(codeFieldBox, 1, 0);
        grid.add(new Label("Name:"), 0, 1);
        grid.add(nameField, 1, 1);
        grid.add(new Label("Skill:"), 0, 2);
        grid.add(skillCombo, 1, 2);
        grid.add(new Label("Characteristic:"), 0, 3);
        grid.add(characCombo, 1, 3);
        grid.add(new Label("Unlock Level:"), 0, 4);
        grid.add(levelSpinner, 1, 4);
        grid.add(new Label("Description:"), 0, 5);
        grid.add(descriptionField, 1, 5);
        grid.add(new Label("Effect:"), 0, 6);
        grid.add(effectField, 1, 6);

        Label hint = new Label("Link to a Skill OR a Characteristic (at least one required)");
        hint.setStyle("-fx-font-size: 10px; -fx-text-fill: #888;");
        grid.add(hint, 1, 7);

        getDialogPane().setContent(grid);
        getDialogPane().setPrefWidth(700);

        Button saveButton = (Button) getDialogPane().lookupButton(saveButtonType);
        Runnable validate = () -> saveButton.setDisable(
                codeField.getText() == null || codeField.getText().trim().isEmpty() ||
                nameField.getText() == null || nameField.getText().trim().isEmpty() ||
                (skillCombo.getValue() == null && characCombo.getValue() == null) ||
                codeChecker.isTaken());
        codeChecker = new CodeUniquenessChecker(abilityService::existsByCode, existingId, codeErrorLabel, validate);
        codeField.textProperty().addListener((_, _, newVal) -> {
            validate.run();
            codeChecker.check(newVal);
        });
        nameField.textProperty().addListener((_, _, _) -> validate.run());
        skillCombo.valueProperty().addListener((_, _, _) -> validate.run());
        characCombo.valueProperty().addListener((_, _, _) -> validate.run());
        validate.run();

        setResultConverter(dialogButton -> {
            if (dialogButton == saveButtonType) {
                var selectedSkill = skillCombo.getValue();
                var selectedCharac = characCombo.getValue();
                return AbilityDTO.builder()
                        .id(existingId)
                        .code(codeField.getText().trim())
                        .skillId(selectedSkill != null ? selectedSkill.id() : null)
                        .skillName(selectedSkill != null ? selectedSkill.name() : "")
                        .characteristicId(selectedCharac != null ? selectedCharac.id() : null)
                        .characteristicName(selectedCharac != null ? selectedCharac.name() : "")
                        .name(nameField.getText().trim())
                        .description(descriptionField.getText() != null ? descriptionField.getText().trim() : "")
                        .unlockLevel(levelSpinner.getValue())
                        .effectDescription(effectField.getText() != null ? effectField.getText().trim() : "")
                        .build();
            }
            return null;
        });
    }
}
