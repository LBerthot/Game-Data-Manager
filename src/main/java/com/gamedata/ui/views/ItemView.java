package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.ItemDTO;
import com.gamedata.service.*;
import com.gamedata.ui.components.ActionBar;
import com.gamedata.ui.components.TierBadge;
import com.gamedata.ui.dialogs.ItemDialog;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class ItemView extends VBox implements RefreshableView {
    private static final String ALL_TIERS = "All Tiers";
    private static final String ALL_TYPES = "All Types";

    private final ItemService itemService;
    private final MaterialService materialService;
    private final ResourceTypeService resourceTypeService;
    private final ResearchService researchService;
    private final TableView<ItemDTO> tableView;
    private final ObservableList<ItemDTO> items;
    private final FilteredList<ItemDTO> filteredItems;
    private final ActionBar actionBar;
    private final ComboBox<String> tierFilter;
    private final ComboBox<String> typeFilter;

    public ItemView() {
        this.itemService = SpringContext.getBean(ItemService.class);
        this.materialService = SpringContext.getBean(MaterialService.class);
        this.resourceTypeService = SpringContext.getBean(ResourceTypeService.class);
        this.researchService = SpringContext.getBean(ResearchService.class);
        this.items = FXCollections.observableArrayList();
        this.filteredItems = new FilteredList<>(items, _ -> true);

        setPadding(new Insets(20));
        setSpacing(15);

        Label title = new Label("Items");
        title.getStyleClass().add("content-header");

        actionBar = new ActionBar();
        
        // Create filter bar
        tierFilter = new ComboBox<>();
        tierFilter.getItems().addAll(ALL_TIERS, "Tier 1", "Tier 2", "Tier 3", "Tier 4", "Tier 5", "Tier 6");
        tierFilter.setValue(ALL_TIERS);
        tierFilter.setOnAction(_ -> applyFilters());

        typeFilter = new ComboBox<>();
        typeFilter.getItems().add(ALL_TYPES);
        typeFilter.setValue(ALL_TYPES);
        typeFilter.setOnAction(_ -> applyFilters());
        
        HBox filterBar = new HBox(10);
        filterBar.getChildren().addAll(new Label("Tier:"), tierFilter, new Label("Type:"), typeFilter);
        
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
        var typeValue = typeFilter.getValue();

        filteredItems.setPredicate(item -> matchesSearch(item, searchText)
                && matchesTier(item, tierValue)
                && matchesType(item, typeValue));
    }

    private static boolean matchesSearch(ItemDTO item, String searchText) {
        if (searchText == null || searchText.isEmpty()) return true;
        var filter = searchText.toLowerCase();
        return item.name().toLowerCase().contains(filter) ||
                item.type().toLowerCase().contains(filter) ||
                (item.researchName() != null && item.researchName().toLowerCase().contains(filter));
    }

    private static boolean matchesTier(ItemDTO item, String tierValue) {
        if (tierValue == null || tierValue.equals(ALL_TIERS)) return true;
        return item.tier() == Integer.parseInt(tierValue.replace("Tier ", ""));
    }

    private static boolean matchesType(ItemDTO item, String typeValue) {
        if (typeValue == null || typeValue.equals(ALL_TYPES)) return true;
        return item.type().equals(typeValue);
    }

    private TableView<ItemDTO> createTableView() {
        TableView<ItemDTO> table = new TableView<>();
        table.setItems(filteredItems);

        var idCol = new TableColumn<ItemDTO, Long>("ID");
        idCol.setCellValueFactory(cell -> new SimpleLongProperty(cell.getValue().id()).asObject());
        idCol.setPrefWidth(60);

        var nameCol = new TableColumn<ItemDTO, String>("Name");
        nameCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().name()));
        nameCol.setPrefWidth(200);

        var typeCol = new TableColumn<ItemDTO, String>("Type");
        typeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().type()));
        typeCol.setPrefWidth(120);

        var tierCol = new TableColumn<ItemDTO, Integer>("Tier");
        tierCol.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().tier()).asObject());
        tierCol.setPrefWidth(80);
        tierCol.setCellFactory(_ -> new TableCell<>() {
            @Override
            protected void updateItem(Integer tier, boolean empty) {
                super.updateItem(tier, empty);
                setGraphic(empty || tier == null ? null : new TierBadge(tier));
            }
        });

        var researchCol = new TableColumn<ItemDTO, String>("Research");
        researchCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().researchName()));
        researchCol.setPrefWidth(150);

        var materialsCol = new TableColumn<ItemDTO, String>("Materials");
        materialsCol.setCellValueFactory(cell -> {
            var names = cell.getValue().materialNames();
            return new SimpleStringProperty(names != null ? String.join(", ", names) : "");
        });
        materialsCol.setPrefWidth(200);

        table.getColumns().addAll(idCol, nameCol, typeCol, tierCol, researchCol, materialsCol);

        table.getSelectionModel().selectedItemProperty().addListener((_, _, newSel) ->
                actionBar.setSelectionState(newSel != null));

        table.setRowFactory(_ -> {
            var row = new TableRow<ItemDTO>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) showEditDialog();
            });
            return row;
        });

        return table;
    }

    private void showAddDialog() {
        new ItemDialog(null, materialService.findAll(), resourceTypeService.findAll(), researchService.findAll())
                .showAndWait().ifPresent(dto -> {
                    itemService.create(dto);
                    refresh();
                });
    }

    private void showEditDialog() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        new ItemDialog(selected, materialService.findAll(), resourceTypeService.findAll(), researchService.findAll())
                .showAndWait().ifPresent(dto -> {
                    itemService.update(dto);
                    refresh();
                });
    }

    private void deleteSelected() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        var confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Item");
        confirm.setHeaderText("Delete %s?".formatted(selected.name()));
        confirm.setContentText("This action cannot be undone.");

        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(_ -> {
                    itemService.delete(selected.id());
                    refresh();
                });
    }

    @Override
    public void refresh() {
        items.clear();
        items.addAll(itemService.findAll());

        var currentType = typeFilter.getValue();
        typeFilter.getItems().clear();
        typeFilter.getItems().add(ALL_TYPES);
        items.stream()
                .map(ItemDTO::type)
                .distinct()
                .sorted()
                .forEach(typeFilter.getItems()::add);
        typeFilter.setValue(typeFilter.getItems().contains(currentType) ? currentType : ALL_TYPES);
    }
}
