package com.gamedata.ui.dialogs;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.ResearchDTO;
import com.gamedata.domain.dto.SkillDTO;
import com.gamedata.service.ResearchService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

public class ResearchDialog extends Dialog<ResearchDTO> {
    private final ResearchService researchService;
    private final TextField codeField;
    private final TextField nameField;
    private final Spinner<Integer> tierSpinner;
    private final TextArea descriptionField;
    private final ComboBox<SkillDTO> skillCombo;
    private final ListView<ResearchDTO> prerequisitesListView;
    private final Label weightLabel;
    private final Label codeErrorLabel;
    private final AtomicBoolean codeExists = new AtomicBoolean(false);
    private final Long existingId;
    private final int existingItemCount;
    private final int childResearchCount;

    public ResearchDialog(ResearchDTO existing, List<SkillDTO> skills, List<ResearchDTO> allResearches) {
        this.existingId = existing != null ? existing.id() : null;
        this.existingItemCount = existing != null ? existing.unlockedItemCount() : 0;
        this.researchService = SpringContext.getBean(ResearchService.class);

        // Count researches that have this research as prerequisite
        this.childResearchCount = existing != null ? (int) allResearches.stream()
                .filter(r -> r.prerequisiteIds().contains(existing.id()))
                .count() : 0;

        setTitle(existing == null ? "Add Research" : "Edit Research");
        setHeaderText(existing == null ? "Create a new research" : "Edit: ".concat(existing.name()));
        setResizable(true);

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(12);
        grid.setPadding(new Insets(20));

        codeField = new TextField();
        codeField.setPromptText("Code (e.g. BASIC_SMELTING)");
        codeField.setPrefWidth(200);

        codeErrorLabel = new Label();
        codeErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
        codeErrorLabel.setMinHeight(18);

        nameField = new TextField();
        nameField.setPromptText("Research name");
        nameField.setPrefWidth(250);

        tierSpinner = new Spinner<>(1, 6, existing != null ? existing.tier() : 1);
        tierSpinner.setEditable(true);
        tierSpinner.setPrefWidth(100);

        descriptionField = new TextArea();
        descriptionField.setPromptText("Description");
        descriptionField.setPrefRowCount(2);
        descriptionField.setWrapText(true);

        skillCombo = new ComboBox<>();
        skillCombo.getItems().add(null);
        skillCombo.getItems().addAll(skills);
        skillCombo.setPrefWidth(250);
        skillCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(SkillDTO s) {
                return s == null ? "-- None --" : s.code().concat(" - ").concat(s.name());
            }

            @Override
            public SkillDTO fromString(String s) {
                return null;
            }
        });

        List<ResearchDTO> availablePrereqs = allResearches.stream()
                .filter(r -> existing == null || !r.id().equals(existing.id()))
                .toList();

        prerequisitesListView = new ListView<>();
        prerequisitesListView.getItems().addAll(availablePrereqs);
        prerequisitesListView.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        prerequisitesListView.setPrefHeight(120);
        prerequisitesListView.setCellFactory(_ -> new ListCell<>() {
            @Override
            protected void updateItem(ResearchDTO item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.name().concat(" (T").concat(String.valueOf(item.tier())).concat(")"));
            }
        });
        
        Button selectAllPrereqs = new Button("All");
        Button selectNonePrereqs = new Button("None");
        selectAllPrereqs.setOnAction(_ -> prerequisitesListView.getSelectionModel().selectAll());
        selectNonePrereqs.setOnAction(_ -> prerequisitesListView.getSelectionModel().clearSelection());
        
        HBox prereqButtons = new HBox(5, selectAllPrereqs, selectNonePrereqs);
        VBox prereqBox = new VBox(5, prerequisitesListView, prereqButtons);
        
        Label prereqHint = new Label("(Select none for root research, or multiple for dependencies)");
        prereqHint.setStyle("-fx-font-size: 10px; -fx-text-fill: #888;");

        // Weight is auto-calculated: items * 3 + direct children count * 5
        weightLabel = new Label();
        weightLabel.setStyle("-fx-font-weight: bold;");
        if (existing != null) {
            updateWeightLabel();
        } else {
            weightLabel.setText("Will be calculated after creation");
        }

        if (existing != null) {
            codeField.setText(existing.code());
            nameField.setText(existing.name());
            descriptionField.setText(existing.description());

            if (existing.skillId() != null) {
                skills.stream()
                        .filter(s -> s.id().equals(existing.skillId()))
                        .findFirst()
                        .ifPresent(skillCombo::setValue);
            }

            if (existing.prerequisiteIds() != null) {
                availablePrereqs.stream()
                        .filter(r -> existing.prerequisiteIds().contains(r.id()))
                        .forEach(r -> prerequisitesListView.getSelectionModel().select(r));
            }
        }

        grid.add(new Label("Code:"), 0, 0);
        var codeFieldBox = new javafx.scene.layout.VBox(3, codeField, codeErrorLabel);
        grid.add(codeFieldBox, 1, 0);
        grid.add(new Label("Name:"), 0, 1);
        grid.add(nameField, 1, 1);
        grid.add(new Label("Tier (1-6):"), 0, 2);
        grid.add(tierSpinner, 1, 2);
        grid.add(new Label("Description:"), 0, 3);
        grid.add(descriptionField, 1, 3);
        grid.add(new Label("Skill:"), 0, 4);
        grid.add(skillCombo, 1, 4);
        grid.add(new Label("Prerequisites:"), 0, 5);
        grid.add(prereqBox, 1, 5);
        grid.add(prereqHint, 1, 6);

        getDialogPane().setContent(grid);
        getDialogPane().setPrefWidth(700);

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
                Set<Long> selectedPrereqIds = prerequisitesListView.getSelectionModel().getSelectedItems()
                        .stream().map(ResearchDTO::id).collect(Collectors.toSet());
                List<String> selectedPrereqNames = prerequisitesListView.getSelectionModel().getSelectedItems()
                        .stream().map(ResearchDTO::name).toList();

                SkillDTO selectedSkill = skillCombo.getValue();

                return new ResearchDTO(
                        existingId,
                        codeField.getText().trim(),
                        nameField.getText().trim(),
                        tierSpinner.getValue(),
                        descriptionField.getText().trim(),
                        selectedSkill != null ? selectedSkill.id() : null,
                        selectedSkill != null ? selectedSkill.name() : "",
                        selectedPrereqIds,
                        selectedPrereqNames,
                        existingItemCount,
                        List.of(),
                        calculateWeight()
                );
            }
            return null;
        });
    }
    
    private void updateWeightLabel() {
        double weight = calculateWeight();
        weightLabel.setText(String.format("%.1f (auto-calculated)", weight));
    }
    
    private double calculateWeight() {
        // Formula: items * 3 + child researches * 5 (no tier, no prerequisites)
        return existingItemCount * 3.0 + childResearchCount * 5.0;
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
            boolean exists = researchService.existsByCode(trimmedCode, existingId);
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
