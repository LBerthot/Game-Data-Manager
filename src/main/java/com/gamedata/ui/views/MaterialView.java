package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.MaterialDTO;
import com.gamedata.service.MaterialService;
import com.gamedata.service.ResourceTypeService;
import com.gamedata.ui.components.ActionBar;
import com.gamedata.ui.components.TableSortHelper;
import com.gamedata.ui.components.TierBadge;
import com.gamedata.ui.dialogs.MaterialDialog;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class MaterialView extends VBox implements RefreshableView {

    private static final String ALL_TIERS = "All Tiers";
    private static final String ALL_RESOURCE_TYPES = "All Resource Types";

    private final MaterialService materialService;
    private final ResourceTypeService resourceTypeService;
    private final TableView<MaterialDTO> tableView;
    private final ObservableList<MaterialDTO> materials;
    private final FilteredList<MaterialDTO> filteredMaterials;
    private final SortedList<MaterialDTO> sortedMaterials;
    private final ActionBar actionBar;
    private final ComboBox<String> tierFilter;
    private final ComboBox<String> resourceTypeFilter;

    public MaterialView() {
        this.materialService = SpringContext.getBean(MaterialService.class);
        this.resourceTypeService = SpringContext.getBean(ResourceTypeService.class);
        this.materials = FXCollections.observableArrayList();
        this.filteredMaterials = new FilteredList<>(materials, _ -> true);
        this.sortedMaterials = new SortedList<>(filteredMaterials);

        setPadding(new Insets(20));
        setSpacing(15);

        Label title = new Label("Materials");
        title.getStyleClass().add("content-header");

        actionBar = new ActionBar();

        tierFilter = new ComboBox<>();
        tierFilter.getItems().addAll(ALL_TIERS, "Tier 1", "Tier 2", "Tier 3", "Tier 4", "Tier 5", "Tier 6");
        tierFilter.setValue(ALL_TIERS);
        tierFilter.setOnAction(_ -> applyFilters());

        resourceTypeFilter = new ComboBox<>();
        resourceTypeFilter.getItems().add(ALL_RESOURCE_TYPES);
        resourceTypeFilter.setValue(ALL_RESOURCE_TYPES);
        resourceTypeFilter.setOnAction(_ -> applyFilters());

        HBox filterBar = new HBox(10);
        filterBar.getChildren().addAll(new Label("Tier:"), tierFilter, new Label("Resource Type:"), resourceTypeFilter);

        setupActionBar();

        tableView = createTableView();
        VBox.setVgrow(tableView, Priority.ALWAYS);

        getChildren().addAll(title, actionBar, filterBar, tableView);
        
        refresh();
    }

    private void setupActionBar() {
        actionBar.getSearchField().textProperty().addListener((_, _, _) -> applyFilters());
        actionBar.getAddButton().setOnAction(_ -> showAddDialog());
        actionBar.getEditButton().setOnAction(_ -> showEditDialog());
        actionBar.getDeleteButton().setOnAction(_ -> deleteSelected());
        actionBar.getRefreshButton().setOnAction(_ -> refresh());
    }

    private void applyFilters() {
        var searchText = actionBar.getSearchField().getText();
        var tierValue = tierFilter.getValue();
        var rtValue = resourceTypeFilter.getValue();

        filteredMaterials.setPredicate(m -> {
            boolean matchesSearch = searchText == null || searchText.isEmpty() ||
                    (m.code() != null && m.code().toLowerCase().contains(searchText.toLowerCase())) ||
                    m.name().toLowerCase().contains(searchText.toLowerCase()) ||
                    (m.resourceTypeName() != null && m.resourceTypeName().toLowerCase().contains(searchText.toLowerCase()));
            boolean matchesTier = tierValue == null || tierValue.equals(ALL_TIERS) ||
                    m.tier() == Integer.parseInt(tierValue.replace("Tier ", ""));
            boolean matchesRt = rtValue == null || rtValue.equals(ALL_RESOURCE_TYPES) ||
                    rtValue.equals(m.resourceTypeName());
            return matchesSearch && matchesTier && matchesRt;
        });
    }

    private TableView<MaterialDTO> createTableView() {
        TableView<MaterialDTO> table = new TableView<>();
        sortedMaterials.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sortedMaterials);

        var idCol = new TableColumn<MaterialDTO, Long>("ID");
        idCol.setCellValueFactory(cell -> new SimpleLongProperty(cell.getValue().id()).asObject());
        idCol.setPrefWidth(60);

        var codeCol = new TableColumn<MaterialDTO, String>("Code");
        codeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().code()));
        codeCol.setPrefWidth(120);

        var nameCol = new TableColumn<MaterialDTO, String>("Name");
        nameCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().name()));
        nameCol.setPrefWidth(200);

        var tierCol = getMaterialDTOIntegerTableColumn();

        var resourceTypeCol = new TableColumn<MaterialDTO, String>("Resource Type");
        resourceTypeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().resourceTypeName()));
        resourceTypeCol.setPrefWidth(200);

        table.getColumns().add(idCol);
        table.getColumns().add(codeCol);
        table.getColumns().add(nameCol);
        table.getColumns().add(tierCol);
        table.getColumns().add(resourceTypeCol);

        table.getSelectionModel().selectedItemProperty().addListener((_, _, newSel) ->
                actionBar.setSelectionState(newSel != null));

        table.setRowFactory(_ -> {
            var row = new TableRow<MaterialDTO>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) showEditDialog();
            });
            return row;
        });

        TableSortHelper.install(table);
        return table;
    }

    private static TableColumn<MaterialDTO, Integer> getMaterialDTOIntegerTableColumn() {
        var tierCol = new TableColumn<MaterialDTO, Integer>("Tier");
        tierCol.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().tier()).asObject());
        tierCol.setPrefWidth(60);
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

        var currentRt = resourceTypeFilter.getValue();
        resourceTypeFilter.getItems().clear();
        resourceTypeFilter.getItems().add(ALL_RESOURCE_TYPES);
        materials.stream()
                .map(MaterialDTO::resourceTypeName)
                .filter(s -> s != null && !s.isEmpty())
                .distinct()
                .sorted()
                .forEach(resourceTypeFilter.getItems()::add);
        resourceTypeFilter.setValue(resourceTypeFilter.getItems().contains(currentRt) ? currentRt : ALL_RESOURCE_TYPES);
    }
}
