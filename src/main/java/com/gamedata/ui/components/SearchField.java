package com.gamedata.ui.components;

import javafx.beans.property.StringProperty;
import javafx.scene.control.TextField;

public class SearchField extends TextField {

    public SearchField() {
        this("Search...");
    }

    public SearchField(String promptText) {
        setPromptText(promptText);
        getStyleClass().add("search-box");
        setPrefWidth(250);
    }

    public StringProperty searchTextProperty() {
        return textProperty();
    }
}
