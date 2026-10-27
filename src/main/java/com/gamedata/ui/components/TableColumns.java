package com.gamedata.ui.components;

import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

import java.util.function.Function;

/**
 * Factory methods for the recurring TableColumn shapes used by the CRUD views:
 * id, plain string/integer/double columns, tier badges and color swatches.
 */
public final class TableColumns {

    private TableColumns() {}

    public static <T> TableColumn<T, Long> idColumn(Function<T, Long> idExtractor) {
        var column = new TableColumn<T, Long>("ID");
        column.setCellValueFactory(cell -> new SimpleLongProperty(idExtractor.apply(cell.getValue())).asObject());
        column.setPrefWidth(60);
        return column;
    }

    public static <T> TableColumn<T, String> column(String title, double width, Function<T, String> valueExtractor) {
        var column = new TableColumn<T, String>(title);
        column.setCellValueFactory(cell -> new SimpleStringProperty(valueExtractor.apply(cell.getValue())));
        column.setPrefWidth(width);
        return column;
    }

    public static <T> TableColumn<T, Integer> intColumn(String title, double width, Function<T, Integer> valueExtractor) {
        var column = new TableColumn<T, Integer>(title);
        column.setCellValueFactory(cell -> new SimpleIntegerProperty(java.util.Objects.requireNonNullElse(valueExtractor.apply(cell.getValue()), 0)).asObject());
        column.setPrefWidth(width);
        return column;
    }

    public static <T> TableColumn<T, Double> doubleColumn(String title, double width, Function<T, Double> valueExtractor) {
        var column = new TableColumn<T, Double>(title);
        column.setCellValueFactory(cell -> new SimpleDoubleProperty(java.util.Objects.requireNonNullElse(valueExtractor.apply(cell.getValue()), 0.0)).asObject());
        column.setPrefWidth(width);
        return column;
    }

    public static <T> TableColumn<T, Integer> tierColumn(Function<T, Integer> tierExtractor) {
        var column = new TableColumn<T, Integer>("Tier");
        column.setCellValueFactory(cell -> new SimpleIntegerProperty(java.util.Objects.requireNonNullElse(tierExtractor.apply(cell.getValue()), 0)).asObject());
        column.setPrefWidth(60);
        column.setCellFactory(_ -> new TableCell<>() {
            @Override
            protected void updateItem(Integer tier, boolean empty) {
                super.updateItem(tier, empty);
                if (empty || tier == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    setGraphic(new TierBadge(tier));
                    setText(null);
                }
            }
        });
        return column;
    }

    /** Column rendering the extracted color as a rounded swatch. */
    public static <T> TableColumn<T, String> colorColumn(double width, Function<T, String> hexExtractor) {
        var column = new TableColumn<T, String>("Color");
        column.setCellValueFactory(cell -> new SimpleStringProperty(hexExtractor.apply(cell.getValue())));
        column.setPrefWidth(width);
        column.setCellFactory(_ -> new TableCell<>() {
            @Override
            protected void updateItem(String colorHex, boolean empty) {
                super.updateItem(colorHex, empty);
                if (empty || colorHex == null) {
                    setGraphic(null);
                } else {
                    var colorRect = new Rectangle(50, 20);
                    colorRect.setFill(Color.web(colorHex));
                    colorRect.setArcWidth(5);
                    colorRect.setArcHeight(5);
                    setGraphic(colorRect);
                }
            }
        });
        return column;
    }
}
