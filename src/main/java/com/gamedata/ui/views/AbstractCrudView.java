package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.service.VersionContextService;
import com.gamedata.ui.components.ActionBar;
import com.gamedata.ui.components.TableSortHelper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.Collection;
import java.util.List;

/**
 * Shared skeleton of the entity CRUD views: title + action bar (search, add/edit/
 * delete/refresh) + filtered/sorted table + double-click edit + delete confirmation.
 * Subclasses initialize their services and filter controls in their constructor,
 * then must call {@link #initialize(Node...)} — which builds the columns, mounts
 * the table and performs the first load.
 */
public abstract class AbstractCrudView<T> extends VBox implements RefreshableView {

    protected final ObservableList<T> items = FXCollections.observableArrayList();
    protected final FilteredList<T> filteredItems = new FilteredList<>(items, _ -> true);
    protected final SortedList<T> sortedItems = new SortedList<>(filteredItems);
    protected final ActionBar actionBar = new ActionBar();
    protected final TableView<T> tableView = new TableView<>();

    protected AbstractCrudView(String title) {
        setPadding(new Insets(20));
        setSpacing(15);

        var titleLabel = new Label(title);
        titleLabel.getStyleClass().add("content-header");

        sortedItems.comparatorProperty().bind(tableView.comparatorProperty());
        tableView.setItems(sortedItems);
        VBox.setVgrow(tableView, Priority.ALWAYS);

        tableView.getSelectionModel().selectedItemProperty().addListener((_, _, selected) -> actionBar.setSelectionState(selected != null));
        tableView.setRowFactory(_ -> {
            var row = new TableRow<T>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    editSelected();
                }
            });
            return row;
        });

        actionBar.getSearchField().textProperty().addListener((_, _, _) -> applyFilters());
        actionBar.getAddButton().setOnAction(_ -> openDialog(null));
        actionBar.getEditButton().setOnAction(_ -> editSelected());
        actionBar.getDeleteButton().setOnAction(_ -> deleteSelected());
        actionBar.getRefreshButton().setOnAction(_ -> refresh());

        getChildren().addAll(titleLabel, actionBar);
    }

    /**
     * Finalizes the view: builds the table columns, mounts the optional filter bar
     * and the table, then loads the data. Call at the END of the subclass constructor.
     */
    protected void initialize(Node... filterBarNodes) {
        tableView.getColumns().setAll(createColumns());
        TableSortHelper.install(tableView);
        getChildren().addAll(filterBarNodes);
        getChildren().add(tableView);
        refresh();
    }

    @Override
    public void refresh() {
        editable = SpringContext.getBean(VersionContextService.class).isActiveVersionEditable();
        actionBar.setEditable(editable);
        items.setAll(loadItems());
        afterRefresh();
    }

    private boolean editable = true;

    /** Optional hook invoked after each data load (e.g. to rebuild filter combos). */
    protected void afterRefresh() {
    }

    /** Rebuilds a combo's items as [allLabel + values], preserving the selection when possible. */
    protected void rebuildCombo(ComboBox<String> combo, String allLabel, Collection<String> values) {
        var selected = combo.getValue();
        combo.getItems().setAll(allLabel);
        combo.getItems().addAll(values);
        combo.setValue(selected != null && combo.getItems().contains(selected) ? selected : allLabel);
    }

    protected String searchText() {
        return actionBar.getSearchField().getText();
    }

    protected static boolean containsIgnoreCase(String value, String filter) {
        return value != null && value.toLowerCase().contains(filter);
    }

    private void openDialog(T existing) {
        var dialog = buildDialog(existing);
        if (dialog == null) return;
        dialog.showAndWait().ifPresent(result -> {
            if (idOf(result) == null) {
                createItem(result);
            } else {
                updateItem(result);
            }
            refresh();
        });
    }

    private void editSelected() {
        if (!editable) {
            return;
        }
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected != null) {
            openDialog(selected);
        }
    }

    private void deleteSelected() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        var confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete %s".formatted(entityLabel()));
        confirm.setHeaderText(deleteHeaderText(selected));
        confirm.setContentText(deleteContentText());

        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(_ -> {
                    deleteItem(selected);
                    refresh();
                });
    }

    protected String deleteHeaderText(T item) {
        return "Delete %s?".formatted(nameOf(item));
    }

    protected String deleteContentText() {
        return "This action cannot be undone.";
    }

    protected abstract List<TableColumn<T, ?>> createColumns();

    protected abstract List<T> loadItems();

    /**
     * Builds the dialog for adding ({@code existing == null}) or editing an item.
     * May return null to abort (e.g. missing prerequisite data — the dialog factory
     * is then responsible for warning the user).
     */
    protected abstract Dialog<T> buildDialog(T existing);

    protected abstract Long idOf(T item);

    protected abstract String nameOf(T item);

    protected abstract String entityLabel();

    protected abstract void applyFilters();

    protected abstract void createItem(T item);

    protected abstract void updateItem(T item);

    protected abstract void deleteItem(T item);
}
