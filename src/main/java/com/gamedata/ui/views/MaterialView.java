package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.MaterialDTO;
import com.gamedata.service.MaterialService;
import com.gamedata.service.ResourceTypeService;
import com.gamedata.ui.components.ActionBar;
import com.gamedata.ui.components.TierBadge;
import com.gamedata.ui.dialogs.MaterialDialog;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class MaterialView extends VBox implements RefreshableView {

    private final MaterialService materialService;
    private final ResourceTypeService resourceTypeService;
    private final TableView<MaterialDTO> tableView;
    private final ObservableList<MaterialDTO> materials;
    private final FilteredList<MaterialDTO> filteredMaterials;
    private final ActionBar actionBar;

    public MaterialView() {
        this.materialService = SpringContext.getBean(MaterialService.class);
        this.resourceTypeService = SpringContext.getBean(ResourceTypeService.class);
        this.materials = FXCollections.observableArrayList();
        this.filteredMaterials = new FilteredList<>(materials, _ -> true);

        setPadding(new Insets(20));
        setSpacing(15);

        Label title = new Label("Materials");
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
            filteredMaterials.setPredicate(m -> {
                if (newVal == null || newVal.isEmpty()) return true;
                var filter = newVal.toLowerCase();
                return m.name().toLowerCase().contains(filter) ||
                        (m.resourceTypeName() != null && m.resourceTypeName().toLowerCase().contains(filter));
            })
        );

        actionBar.getAddButton().setOnAction(_ -> showAddDialog());
        actionBar.getEditButton().setOnAction(_ -> showEditDialog());
        actionBar.getDeleteButton().setOnAction(_ -> deleteSelected());
        actionBar.getRefreshButton().setOnAction(_ -> refresh());
    }

    private TableView<MaterialDTO> createTableView() {
        TableView<MaterialDTO> table = new TableView<>();
        table.setItems(filteredMaterials);

        var idCol = new TableColumn<MaterialDTO, Long>("ID");
        idCol.setCellValueFactory(cell -> new SimpleLongProperty(cell.getValue().id()).asObject());
        idCol.setPrefWidth(60);

        var nameCol = new TableColumn<MaterialDTO, String>("Name");
        nameCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().name()));
        nameCol.setPrefWidth(200);

        var tierCol = getMaterialDTOIntegerTableColumn();

        var resourceTypeCol = new TableColumn<MaterialDTO, String>("Resource Type");
        resourceTypeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().resourceTypeName()));
        resourceTypeCol.setPrefWidth(200);

        table.getColumns().addAll(idCol, nameCol, tierCol, resourceTypeCol);

        table.getSelectionModel().selectedItemProperty().addListener((_, _, newSel) ->
                actionBar.setSelectionState(newSel != null));

        table.setRowFactory(_ -> {
            var row = new TableRow<MaterialDTO>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) showEditDialog();
            });
            return row;
        });

        return table;
    }

    private static TableColumn<MaterialDTO, Integer> getMaterialDTOIntegerTableColumn() {
        var tierCol = new TableColumn<MaterialDTO, Integer>("Tier");
        tierCol.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().tier()).asObject());
        tierCol.setPrefWidth(80);
        tierCol.setCellFactory(_ -> new TableCell<>() {
            @Override
            protected void updateItem(Integer tier, boolean empty) {
                super.updateItem(tier, empty);
                setGraphic(empty || tier == null ? null : new TierBadge(tier));
            }
        });
        return tierCol;
    }

    private void showAddDialog() {
        new MaterialDialog(null, resourceTypeService.findAll())
                .showAndWait().ifPresent(dto -> {
                    materialService.create(dto);
                    refresh();
                });
    }

    private void showEditDialog() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        new MaterialDialog(selected, resourceTypeService.findAll())
                .showAndWait().ifPresent(dto -> {
                    materialService.update(dto);
                    refresh();
                });
    }

    private void deleteSelected() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        var confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Material");
        confirm.setHeaderText("Delete %s?".formatted(selected.name()));
        confirm.setContentText("This action cannot be undone.");

        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(_ -> {
                    materialService.delete(selected.id());
                    refresh();
                });
    }

    @Override
    public void refresh() {
        materials.clear();
        materials.addAll(materialService.findAll());
    }
}
