package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.ResourceTypeDTO;
import com.gamedata.service.ResourceTypeService;
import com.gamedata.ui.components.ActionBar;
import com.gamedata.ui.components.TableSortHelper;
import com.gamedata.ui.dialogs.ResourceTypeDialog;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Objects;

public class ResourceTypeView extends VBox implements RefreshableView {

    private final ResourceTypeService resourceTypeService;
    private final TableView<ResourceTypeDTO> tableView;
    private final ObservableList<ResourceTypeDTO> resourceTypes;
    private final FilteredList<ResourceTypeDTO> filteredResourceTypes;
    private final SortedList<ResourceTypeDTO> sortedResourceTypes;
    private final ActionBar actionBar;

    public ResourceTypeView() {
        this.resourceTypeService = SpringContext.getBean(ResourceTypeService.class);
        this.resourceTypes = FXCollections.observableArrayList();
        this.filteredResourceTypes = new FilteredList<>(resourceTypes, _ -> true);
        this.sortedResourceTypes = new SortedList<>(filteredResourceTypes);

        setPadding(new Insets(20));
        setSpacing(15);

        Label title = new Label("Resource Types");
        title.getStyleClass().add("content-header");

        actionBar = new ActionBar();
        setupActionBar();

        tableView = createTableView();
        VBox.setVgrow(tableView, Priority.ALWAYS);

        getChildren().addAll(title, actionBar, tableView);
        
        refresh();
    }

    private void setupActionBar() {
        actionBar.getSearchField().textProperty().addListener((_, _, newVal) ->
            filteredResourceTypes.setPredicate(rt -> {
                if (newVal == null || newVal.isEmpty()) return true;
                var filter = newVal.toLowerCase();
                return (rt.code() != null && rt.code().toLowerCase().contains(filter)) ||
                        rt.name().toLowerCase().contains(filter) ||
                        (rt.description() != null && rt.description().toLowerCase().contains(filter));
            })
        );

        actionBar.getAddButton().setOnAction(_ -> showAddDialog());
        actionBar.getEditButton().setOnAction(_ -> showEditDialog());
        actionBar.getDeleteButton().setOnAction(_ -> deleteSelected());
        actionBar.getRefreshButton().setOnAction(_ -> refresh());
    }

    private TableView<ResourceTypeDTO> createTableView() {
        TableView<ResourceTypeDTO> table = new TableView<>();
        sortedResourceTypes.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sortedResourceTypes);

        var idCol = new TableColumn<ResourceTypeDTO, Long>("ID");
        idCol.setCellValueFactory(cell -> new SimpleLongProperty(cell.getValue().id()).asObject());
        idCol.setPrefWidth(60);

        var codeCol = new TableColumn<ResourceTypeDTO, String>("Code");
        codeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().code()));
        codeCol.setPrefWidth(120);

        var nameCol = new TableColumn<ResourceTypeDTO, String>("Name");
        nameCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().name()));
        nameCol.setPrefWidth(150);

        var durabilityCol = new TableColumn<ResourceTypeDTO, Double>("Durability");
        durabilityCol.setCellValueFactory(cell -> new SimpleDoubleProperty(Objects.requireNonNullElse(cell.getValue().durability(), 0.0)).asObject());
        durabilityCol.setPrefWidth(100);

        var weightCol = new TableColumn<ResourceTypeDTO, Double>("Weight");
        weightCol.setCellValueFactory(cell -> new SimpleDoubleProperty(Objects.requireNonNullElse(cell.getValue().weight(), 0.0)).asObject());
        weightCol.setPrefWidth(100);

        var inflammabilityCol = new TableColumn<ResourceTypeDTO, Double>("Inflammability");
        inflammabilityCol.setCellValueFactory(cell -> new SimpleDoubleProperty(Objects.requireNonNullElse(cell.getValue().inflammability(), 0.0)).asObject());
        inflammabilityCol.setPrefWidth(130);

        var decayCol = new TableColumn<ResourceTypeDTO, Double>("Decay Rate");
        decayCol.setCellValueFactory(cell -> new SimpleDoubleProperty(Objects.requireNonNullElse(cell.getValue().decayRate(), 0.0)).asObject());
        decayCol.setPrefWidth(100);

        var materialCountCol = new TableColumn<ResourceTypeDTO, Integer>("Materials");
        materialCountCol.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().materialCount()).asObject());
        materialCountCol.setPrefWidth(100);

        table.getColumns().addAll(List.of(idCol, codeCol, nameCol, durabilityCol, weightCol, inflammabilityCol, decayCol, materialCountCol));

        table.getSelectionModel().selectedItemProperty().addListener((_, _, newSel) ->
                actionBar.setSelectionState(newSel != null));

        table.setRowFactory(_ -> {
            var row = new TableRow<ResourceTypeDTO>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) showEditDialog();
            });
            return row;
        });

        TableSortHelper.install(table);
        return table;
    }

    private void showAddDialog() {
        new ResourceTypeDialog(null).showAndWait().ifPresent(dto -> {
            resourceTypeService.create(dto);
            refresh();
        });
    }

    private void showEditDialog() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        new ResourceTypeDialog(selected).showAndWait().ifPresent(dto -> {
            resourceTypeService.update(dto);
            refresh();
        });
    }

    private void deleteSelected() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        var confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Resource Type");
        confirm.setHeaderText("Delete %s?".formatted(selected.name()));
        confirm.setContentText("This will also affect related materials. This action cannot be undone.");

        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(_ -> {
                    resourceTypeService.delete(selected.id());
                    refresh();
                });
    }

    @Override
    public void refresh() {
        resourceTypes.clear();
        resourceTypes.addAll(resourceTypeService.findAll());
    }
}
