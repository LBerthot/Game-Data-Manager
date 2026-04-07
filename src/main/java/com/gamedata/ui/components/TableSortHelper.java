package com.gamedata.ui.components;

import javafx.collections.ObservableList;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/**
 * Generic helper that enables click-to-sort on TableView columns.
 * Cycle: ASC → DESC → unsorted (default Code sort).
 * Default sort is by the second column (assumed to be Code) ascending.
 */
public final class TableSortHelper {

    private TableSortHelper() {}

    /**
     * Configures all columns of the given table for click-to-sort cycling.
     * The first column is used as the default sort (ascending).
     *
     * @param table the TableView to configure
     */
    public static <T> void install(TableView<T> table) {
        ObservableList<TableColumn<T, ?>> columns = table.getColumns();
        if (columns.isEmpty()) return;

        TableColumn<T, ?> defaultCol = columns.size() > 1 ? columns.get(1) : columns.getFirst();

        // Disable built-in sort and install custom click handlers
        for (TableColumn<T, ?> col : columns) {
            col.setSortable(false);
        }

        for (TableColumn<T, ?> col : columns) {
            col.setGraphic(buildLabel(col.getText()));
            col.setText("");

            col.getGraphic().setOnMouseClicked(_ -> {
                var currentOrder = table.getSortOrder();

                if (currentOrder.size() == 1 && currentOrder.getFirst() == col) {
                    if (col.getSortType() == TableColumn.SortType.ASCENDING) {
                        col.setSortType(TableColumn.SortType.DESCENDING);
                        col.setSortable(true);
                        table.getSortOrder().clear();
                        table.getSortOrder().add(col);
                        updateArrows(columns, col, "▼");
                    } else {
                        // Was DESC → go to unsorted (default Code asc)
                        resetToDefault(table, columns, defaultCol);
                    }
                } else {
                    // Not currently sorted by this column → sort ASC
                    clearArrows(columns);
                    col.setSortType(TableColumn.SortType.ASCENDING);
                    col.setSortable(true);
                    table.getSortOrder().clear();
                    table.getSortOrder().add(col);
                    updateArrows(columns, col, "▲");
                }
            });
        }

        // Set initial default sort by Code ascending
        defaultCol.setSortType(TableColumn.SortType.ASCENDING);
        defaultCol.setSortable(true);
        table.getSortOrder().clear();
        table.getSortOrder().add(defaultCol);
        updateArrows(columns, defaultCol, "▲");
    }

    private static <T> void resetToDefault(TableView<T> table, ObservableList<TableColumn<T, ?>> columns, TableColumn<T, ?> defaultCol) {
        clearArrows(columns);
        for (TableColumn<T, ?> c : columns) {
            c.setSortable(false);
        }
        defaultCol.setSortType(TableColumn.SortType.ASCENDING);
        defaultCol.setSortable(true);
        table.getSortOrder().clear();
        table.getSortOrder().add(defaultCol);
        updateArrows(columns, defaultCol, "▲");
    }

    private static <T> void updateArrows(ObservableList<TableColumn<T, ?>> columns, TableColumn<T, ?> activeCol, String arrow) {
        for (TableColumn<T, ?> c : columns) {
            if (c.getGraphic() instanceof javafx.scene.control.Label label) {
                String base = label.getText().replaceAll(" [▲▼]$", "");
                label.setText(c == activeCol ? base.concat(" ").concat(arrow) : base);
            }
        }
    }

    private static <T> void clearArrows(ObservableList<TableColumn<T, ?>> columns) {
        for (TableColumn<T, ?> c : columns) {
            if (c.getGraphic() instanceof javafx.scene.control.Label label) {
                label.setText(label.getText().replaceAll(" [▲▼]$", ""));
            }
        }
    }

    private static javafx.scene.control.Label buildLabel(String text) {
        var label = new javafx.scene.control.Label(text);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setStyle("-fx-cursor: hand;");
        return label;
    }
}
