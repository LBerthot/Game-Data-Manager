package com.gamedata.ui.dialogs;

import com.gamedata.domain.dto.*;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class ItemDialog extends Dialog<ItemDTO> {
    private final TextField nameField;
    private final ComboBox<String> typeCombo;
    
    private static final List<String> ITEM_TYPES = List.of("Item", "Prefab", "Fonctionality", "Other");
    private final Spinner<Integer> tierSpinner;
    private final TextArea descriptionField;
    private final ListView<MaterialDTO> materialsListView;
    private final ListView<ResourceTypeDTO> resourceTypesListView;
    private final ComboBox<ResearchDTO> researchCombo;
    private final Long existingId;

    public ItemDialog(ItemDTO existing, List<MaterialDTO> materials, List<ResourceTypeDTO> resourceTypes, List<ResearchDTO> researches) {
        this.existingId = existing != null ? existing.id() : null;

        setTitle(existing == null ? "Add Item" : "Edit Item");
        setHeaderText(existing == null ? "Create a new item" : "Edit: ".concat(existing.name()));
        setResizable(true);

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        nameField = new TextField();
        nameField.setPromptText("Item name");
        nameField.setPrefWidth(250);

        typeCombo = new ComboBox<>();
        typeCombo.getItems().addAll(ITEM_TYPES);
        typeCombo.setEditable(true);
        typeCombo.setPrefWidth(250);
        typeCombo.setPromptText("Select or enter type");

        tierSpinner = new Spinner<>(1, 6, existing != null ? existing.tier() : 1);
        tierSpinner.setEditable(true);
        tierSpinner.setPrefWidth(100);

        descriptionField = new TextArea();
        descriptionField.setPromptText("Description");
        descriptionField.setPrefRowCount(2);
        descriptionField.setWrapText(true);

        materialsListView = new ListView<>();
        materialsListView.getItems().addAll(materials);
        materialsListView.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        materialsListView.setPrefHeight(100);
        materialsListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(MaterialDTO item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.name().concat(" (T").concat(String.valueOf(item.tier())).concat(")"));
            }
        });

        resourceTypesListView = new ListView<>();
        resourceTypesListView.getItems().addAll(resourceTypes);
        resourceTypesListView.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        resourceTypesListView.setPrefHeight(100);
        resourceTypesListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(ResourceTypeDTO item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.name());
            }
        });

        Button selectAllMaterials = new Button("All");
        Button selectNoneMaterials = new Button("None");
        selectAllMaterials.setOnAction(e -> materialsListView.getSelectionModel().selectAll());
        selectNoneMaterials.setOnAction(e -> {
            materialsListView.getSelectionModel().clearSelection();
            validateForm(null);
        });

        Button selectAllRT = new Button("All");
        Button selectNoneRT = new Button("None");
        selectAllRT.setOnAction(e -> resourceTypesListView.getSelectionModel().selectAll());
        selectNoneRT.setOnAction(e -> {
            resourceTypesListView.getSelectionModel().clearSelection();
            validateForm(null);
        });

        javafx.scene.layout.HBox materialsButtons = new javafx.scene.layout.HBox(5, selectAllMaterials, selectNoneMaterials);
        javafx.scene.layout.HBox rtButtons = new javafx.scene.layout.HBox(5, selectAllRT, selectNoneRT);

        VBox materialsBox = new VBox(5, materialsListView, materialsButtons);
        VBox rtBox = new VBox(5, resourceTypesListView, rtButtons);

        researchCombo = new ComboBox<>();
        researchCombo.getItems().add(null);
        researchCombo.getItems().addAll(researches);
        researchCombo.setPrefWidth(250);
        researchCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(ResearchDTO r) {
                return r == null ? "-- None --" : r.name() + " (T" + r.tier() + ")";
            }

            @Override
            public ResearchDTO fromString(String s) {
                return null;
            }
        });

        if (existing != null) {
            nameField.setText(existing.name());
            typeCombo.setValue(existing.type());
            descriptionField.setText(existing.description());

            if (existing.materialIds() != null) {
                materials.stream()
                        .filter(m -> existing.materialIds().contains(m.id()))
                        .forEach(m -> materialsListView.getSelectionModel().select(m));
            }

            if (existing.resourceTypeIds() != null) {
                resourceTypes.stream()
                        .filter(rt -> existing.resourceTypeIds().contains(rt.id()))
                        .forEach(rt -> resourceTypesListView.getSelectionModel().select(rt));
            }

            if (existing.researchId() != null) {
                researches.stream()
                        .filter(r -> r.id().equals(existing.researchId()))
                        .findFirst()
                        .ifPresent(researchCombo::setValue);
            }
        }

        grid.add(new Label("Name:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Type:"), 0, 1);
        grid.add(typeCombo, 1, 1);
        grid.add(new Label("Tier (1-6):"), 0, 2);
        grid.add(tierSpinner, 1, 2);
        grid.add(new Label("Description:"), 0, 3);
        grid.add(descriptionField, 1, 3);
        grid.add(new Label("Materials:"), 0, 4);
        grid.add(materialsBox, 1, 4);
        grid.add(new Label("Resource Types:"), 0, 5);
        grid.add(rtBox, 1, 5);
        grid.add(new Label("Research:"), 0, 6);
        grid.add(researchCombo, 1, 6);

        Label validationLabel = new Label("* At least one Material or Resource Type required");
        validationLabel.setStyle("-fx-text-fill: #ff6b6b; -fx-font-size: 11px;");
        grid.add(validationLabel, 1, 7);

        getDialogPane().setContent(grid);
        getDialogPane().setPrefWidth(500);

        Button saveButton = (Button) getDialogPane().lookupButton(saveButtonType);

        nameField.textProperty().addListener((obs, oldVal, newVal) -> validateForm(saveButton));
        typeCombo.valueProperty().addListener((obs, oldVal, newVal) -> validateForm(saveButton));
        typeCombo.getEditor().textProperty().addListener((obs, oldVal, newVal) -> validateForm(saveButton));
        materialsListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> validateForm(saveButton));
        resourceTypesListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> validateForm(saveButton));

        selectAllMaterials.setOnAction(e -> { materialsListView.getSelectionModel().selectAll(); validateForm(saveButton); });
        selectNoneMaterials.setOnAction(e -> { materialsListView.getSelectionModel().clearSelection(); validateForm(saveButton); });
        selectAllRT.setOnAction(e -> { resourceTypesListView.getSelectionModel().selectAll(); validateForm(saveButton); });
        selectNoneRT.setOnAction(e -> { resourceTypesListView.getSelectionModel().clearSelection(); validateForm(saveButton); });

        validateForm(saveButton);

        setResultConverter(dialogButton -> {
            if (dialogButton == saveButtonType) {
                Set<Long> selectedMaterialIds = materialsListView.getSelectionModel().getSelectedItems()
                        .stream().map(MaterialDTO::id).collect(Collectors.toSet());
                List<String> selectedMaterialNames = materialsListView.getSelectionModel().getSelectedItems()
                        .stream().map(MaterialDTO::name).toList();

                Set<Long> selectedRTIds = resourceTypesListView.getSelectionModel().getSelectedItems()
                        .stream().map(ResourceTypeDTO::id).collect(Collectors.toSet());
                List<String> selectedRTNames = resourceTypesListView.getSelectionModel().getSelectedItems()
                        .stream().map(ResourceTypeDTO::name).toList();

                ResearchDTO selectedResearch = researchCombo.getValue();

                String type = typeCombo.getValue() != null ? typeCombo.getValue() : typeCombo.getEditor().getText();
                return ItemDTO.builder()
                        .id(existingId)
                        .name(nameField.getText().trim())
                        .type(type != null ? type.trim() : "")
                        .tier(tierSpinner.getValue())
                        .description(descriptionField.getText().trim())
                        .materialIds(selectedMaterialIds)
                        .materialNames(selectedMaterialNames)
                        .resourceTypeIds(selectedRTIds)
                        .resourceTypeNames(selectedRTNames)
                        .researchId(selectedResearch != null ? selectedResearch.id() : null)
                        .researchName(selectedResearch != null ? selectedResearch.name() : "")
                        .build();
            }
            return null;
        });
    }

    private void validateForm(Button saveButton) {
        if (saveButton == null) return;
        
        boolean nameValid = nameField.getText() != null && !nameField.getText().trim().isEmpty();
        String type = typeCombo.getValue() != null ? typeCombo.getValue() : typeCombo.getEditor().getText();
        boolean typeValid = type != null && !type.trim().isEmpty();
        boolean hasSelection = !materialsListView.getSelectionModel().getSelectedItems().isEmpty() || !resourceTypesListView.getSelectionModel().getSelectedItems().isEmpty();
        
        saveButton.setDisable(!(nameValid && typeValid && hasSelection));
    }
}
