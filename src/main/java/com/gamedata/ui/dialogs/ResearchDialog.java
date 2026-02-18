package com.gamedata.ui.dialogs;

import com.gamedata.domain.dto.ResearchDTO;
import com.gamedata.domain.dto.SkillDTO;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class ResearchDialog extends Dialog<ResearchDTO> {
    private final TextField nameField;
    private final Spinner<Integer> tierSpinner;
    private final TextArea descriptionField;
    private final ComboBox<SkillDTO> skillCombo;
    private final ListView<ResearchDTO> prerequisitesListView;
    private final Label weightLabel;
    private final Long existingId;
    private final int existingItemCount;
    private final int childResearchCount;

    public ResearchDialog(ResearchDTO existing, List<SkillDTO> skills, List<ResearchDTO> allResearches) {
        this.existingId = existing != null ? existing.id() : null;
        this.existingItemCount = existing != null ? existing.unlockedItemCount() : 0;

        // Count researches that have this research as prerequisite
        this.childResearchCount = existing != null ? (int) allResearches.stream()
                .filter(r -> r.prerequisiteIds().contains(existing.id()))
                .count() : 0;

        setTitle(existing == null ? "Add Research" : "Edit Research");
        setHeaderText(existing == null ? "Create a new research" : "Edit: " + existing.name());
        setResizable(true);

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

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
                return s == null ? "-- None --" : s.name();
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
        prerequisitesListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(ResearchDTO item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.name() + " (T" + item.tier() + ")");
            }
        });
        
        Button selectAllPrereqs = new Button("All");
        Button selectNonePrereqs = new Button("None");
        selectAllPrereqs.setOnAction(e -> prerequisitesListView.getSelectionModel().selectAll());
        selectNonePrereqs.setOnAction(e -> prerequisitesListView.getSelectionModel().clearSelection());
        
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

        grid.add(new Label("Name:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Tier (1-6):"), 0, 1);
        grid.add(tierSpinner, 1, 1);
        grid.add(new Label("Description:"), 0, 2);
        grid.add(descriptionField, 1, 2);
        grid.add(new Label("Skill:"), 0, 3);
        grid.add(skillCombo, 1, 3);
        grid.add(new Label("Prerequisites:"), 0, 4);
        grid.add(prereqBox, 1, 4);
        grid.add(prereqHint, 1, 5);

        getDialogPane().setContent(grid);
        getDialogPane().setPrefWidth(500);

        Button saveButton = (Button) getDialogPane().lookupButton(saveButtonType);

        nameField.textProperty().addListener((obs, oldVal, newVal) ->
                saveButton.setDisable(newVal == null || newVal.trim().isEmpty()));
        
        saveButton.setDisable(nameField.getText() == null || nameField.getText().trim().isEmpty());

        setResultConverter(dialogButton -> {
            if (dialogButton == saveButtonType) {
                Set<Long> selectedPrereqIds = prerequisitesListView.getSelectionModel().getSelectedItems()
                        .stream().map(ResearchDTO::id).collect(Collectors.toSet());
                List<String> selectedPrereqNames = prerequisitesListView.getSelectionModel().getSelectedItems()
                        .stream().map(ResearchDTO::name).toList();

                SkillDTO selectedSkill = skillCombo.getValue();

                return new ResearchDTO(
                        existingId,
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
}
