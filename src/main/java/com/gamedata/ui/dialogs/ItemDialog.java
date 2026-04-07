package com.gamedata.ui.dialogs;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.*;
import com.gamedata.service.ItemService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

public class ItemDialog extends Dialog<ItemDTO> {
    private final ItemService itemService;
    private final TextField codeField;
    private final TextField nameField;
    private final ComboBox<String> typeCombo;
    private final Label codeErrorLabel;
    private final AtomicBoolean codeExists = new AtomicBoolean(false);
    
    private static final List<String> ITEM_TYPES = List.of("Item", "Prefab", "Fonctionality", "Other");
    private final Spinner<Integer> tierSpinner;
    private final TextArea descriptionField;
    private final ListView<MaterialDTO> materialsListView;
    private final ListView<ResourceTypeDTO> resourceTypesListView;
    private final ComboBox<ResearchDTO> researchCombo;
    private final Long existingId;

    public ItemDialog(ItemDTO existing, List<MaterialDTO> materials, List<ResourceTypeDTO> resourceTypes, List<ResearchDTO> researches) {
        this.existingId = existing != null ? existing.id() : null;
        this.itemService = SpringContext.getBean(ItemService.class);

        setTitle(existing == null ? "Add Item" : "Edit Item");
        setHeaderText(existing == null ? "Create a new item" : "Edit: ".concat(existing.name()));
        setResizable(true);

        ButtonType saveButtonType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(12);
        grid.setPadding(new Insets(20));

        codeField = new TextField();
        codeField.setPromptText("Code (e.g. IRON_SWORD)");
        codeField.setPrefWidth(200);

        codeErrorLabel = new Label();
        codeErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 11px;");
        codeErrorLabel.setMinHeight(18);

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
        materialsListView.setCellFactory(_ -> new ListCell<>() {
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
        resourceTypesListView.setCellFactory(_ -> new ListCell<>() {
            @Override
            protected void updateItem(ResourceTypeDTO item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.name());
            }
        });

        Button selectAllMaterials = new Button("All");
        Button selectNoneMaterials = new Button("None");
        selectAllMaterials.setOnAction(_ -> materialsListView.getSelectionModel().selectAll());
        selectNoneMaterials.setOnAction(_ -> {
            materialsListView.getSelectionModel().clearSelection();
            validateForm(null);
        });

        Button selectAllRT = new Button("All");
        Button selectNoneRT = new Button("None");
        selectAllRT.setOnAction(_ -> resourceTypesListView.getSelectionModel().selectAll());
        selectNoneRT.setOnAction(_ -> {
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
                return r == null ? "-- None --" : r.name().concat(" (T").concat(String.valueOf(r.tier())).concat(")");
            }

            @Override
            public ResearchDTO fromString(String s) {
                return null;
            }
        });

        if (existing != null) {
            codeField.setText(existing.code());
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

        grid.add(new Label("Code:"), 0, 0);
        var codeFieldBox = new javafx.scene.layout.VBox(3, codeField, codeErrorLabel);
        grid.add(codeFieldBox, 1, 0);
        grid.add(new Label("Name:"), 0, 1);
        grid.add(nameField, 1, 1);
        grid.add(new Label("Type:"), 0, 2);
        grid.add(typeCombo, 1, 2);
        grid.add(new Label("Tier (1-6):"), 0, 3);
        grid.add(tierSpinner, 1, 3);
        grid.add(new Label("Description:"), 0, 4);
        grid.add(descriptionField, 1, 4);
        grid.add(new Label("Materials:"), 0, 5);
        grid.add(materialsBox, 1, 5);
        grid.add(new Label("Resource Types:"), 0, 6);
        grid.add(rtBox, 1, 6);
        grid.add(new Label("Research:"), 0, 7);
        grid.add(researchCombo, 1, 7);

        Label validationLabel = new Label("* At least one Material or Resource Type required");
        validationLabel.setStyle("-fx-text-fill: #ff6b6b; -fx-font-size: 11px;");
        grid.add(validationLabel, 1, 8);

        getDialogPane().setContent(grid);
        getDialogPane().setPrefWidth(700);

        Button saveButton = (Button) getDialogPane().lookupButton(saveButtonType);

        codeField.textProperty().addListener((_, _, newVal) -> {
            validateForm(saveButton);
            checkCodeUniqueness(newVal, saveButton);
        });
        nameField.textProperty().addListener((_, _, _) -> validateForm(saveButton));
        typeCombo.valueProperty().addListener((_, _, _) -> validateForm(saveButton));
        typeCombo.getEditor().textProperty().addListener((_, _, _) -> validateForm(saveButton));
        materialsListView.getSelectionModel().selectedItemProperty().addListener((_, _, _) -> validateForm(saveButton));
        resourceTypesListView.getSelectionModel().selectedItemProperty().addListener((_, _, _) -> validateForm(saveButton));

        selectAllMaterials.setOnAction(_ -> { materialsListView.getSelectionModel().selectAll(); validateForm(saveButton); });
        selectNoneMaterials.setOnAction(_ -> { materialsListView.getSelectionModel().clearSelection(); validateForm(saveButton); });
        selectAllRT.setOnAction(_ -> { resourceTypesListView.getSelectionModel().selectAll(); validateForm(saveButton); });
        selectNoneRT.setOnAction(_ -> { resourceTypesListView.getSelectionModel().clearSelection(); validateForm(saveButton); });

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
                        .code(codeField.getText().trim())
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
        
        boolean codeValid = codeField.getText() != null && !codeField.getText().trim().isEmpty();
        boolean nameValid = nameField.getText() != null && !nameField.getText().trim().isEmpty();
        String type = typeCombo.getValue() != null ? typeCombo.getValue() : typeCombo.getEditor().getText();
        boolean typeValid = type != null && !type.trim().isEmpty();
        boolean hasSelection = !materialsListView.getSelectionModel().getSelectedItems().isEmpty() || !resourceTypesListView.getSelectionModel().getSelectedItems().isEmpty();
        boolean codeUnique = !codeExists.get();
        
        saveButton.setDisable(!(codeValid && nameValid && typeValid && hasSelection && codeUnique));
    }

    private void checkCodeUniqueness(String code, Button saveButton) {
        if (code == null || code.trim().isEmpty()) {
            codeExists.set(false);
            codeErrorLabel.setText("");
            Platform.runLater(() -> validateForm(saveButton));
            return;
        }
        String trimmedCode = code.trim();
        // Check uniqueness in background thread
        new Thread(() -> {
            boolean exists = itemService.existsByCode(trimmedCode, existingId);
            codeExists.set(exists);
            Platform.runLater(() -> {
                if (exists) {
                    codeErrorLabel.setText("Code already exists!");
                } else {
                    codeErrorLabel.setText("");
                }
                validateForm(saveButton);
            });
        }).start();
    }
}
