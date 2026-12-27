package com.gamedata.ui.components;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import lombok.Getter;

@Getter
public class ActionBar extends HBox {
    public static final String BUTTON = "button";
    private final SearchField searchField;
    private final Button addButton;
    private final Button editButton;
    private final Button deleteButton;
    private final Button refreshButton;
    private boolean editable = true;
    private boolean hasSelection;

    public ActionBar() {
        setSpacing(10);
        setAlignment(Pos.CENTER_LEFT);
        getStyleClass().add("action-bar");

        searchField = new SearchField();

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        addButton = new Button("Add");
        addButton.getStyleClass().addAll(BUTTON, "button-primary");

        editButton = new Button("Edit");
        editButton.getStyleClass().add(BUTTON);
        editButton.setDisable(true);

        deleteButton = new Button("Delete");
        deleteButton.getStyleClass().addAll(BUTTON, "button-danger");
        deleteButton.setDisable(true);

        refreshButton = new Button("Refresh");
        refreshButton.getStyleClass().add(BUTTON);

        getChildren().addAll(searchField, spacer, addButton, editButton, deleteButton, refreshButton);
    }

    public void setSelectionState(boolean hasSelection) {
        this.hasSelection = hasSelection;
        updateButtons();
    }

    /** Read-only context: mutation buttons stay disabled regardless of selection. */
    public void setEditable(boolean editable) {
        this.editable = editable;
        updateButtons();
    }

    private void updateButtons() {
        addButton.setDisable(!editable);
        editButton.setDisable(!editable || !hasSelection);
        deleteButton.setDisable(!editable || !hasSelection);
    }
}
