package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.ItemDTO;
import com.gamedata.service.ItemService;
import com.gamedata.service.MaterialService;
import com.gamedata.service.ResearchService;
import com.gamedata.service.ResourceTypeService;
import com.gamedata.ui.components.ActionBar;
import com.gamedata.ui.components.TableSortHelper;
import com.gamedata.ui.components.TierBadge;
import com.gamedata.ui.dialogs.ItemDialog;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

public class ItemView extends VBox implements RefreshableView {
    private static final String ALL_TIERS = "All Tiers";
    private static final String ALL_TYPES = "All Types";
    private static final String ALL_RESEARCHES = "All Researches";
    private static final String ALL_MATERIALS = "All Materials";
    private static final String ALL_RESOURCES = "All Resources";

    private final ItemService itemService;
    private final MaterialService materialService;
    private final ResourceTypeService resourceTypeService;
    private final ResearchService researchService;
    private final TableView<ItemDTO> tableView;
    private final ObservableList<ItemDTO> items;
    private final FilteredList<ItemDTO> filteredItems;
    private final SortedList<ItemDTO> sortedItems;
    private final ActionBar actionBar;
    private final ComboBox<String> tierFilter;
    private final ComboBox<String> typeFilter;
    private final ComboBox<String> researchFilter;
    private final ComboBox<String> materialFilter;
    private final ComboBox<String> resourceFilter;

    public ItemView() {
        this.itemService = SpringContext.getBean(ItemService.class);
        this.materialService = SpringContext.getBean(MaterialService.class);
        this.resourceTypeService = SpringContext.getBean(ResourceTypeService.class);
        this.researchService = SpringContext.getBean(ResearchService.class);
        this.items = FXCollections.observableArrayList();
        this.filteredItems = new FilteredList<>(items, _ -> true);
        this.sortedItems = new SortedList<>(filteredItems);

        setPadding(new Insets(20));
        setSpacing(15);

        Label title = new Label("Items");
        title.getStyleClass().add("content-header");

        actionBar = new ActionBar();
        
        tierFilter = new ComboBox<>();
        tierFilter.getItems().addAll(ALL_TIERS, "Tier 1", "Tier 2", "Tier 3", "Tier 4", "Tier 5", "Tier 6");
        tierFilter.setValue(ALL_TIERS);
        tierFilter.setOnAction(_ -> applyFilters());

        typeFilter = new ComboBox<>();
        typeFilter.getItems().add(ALL_TYPES);
        typeFilter.setValue(ALL_TYPES);
        typeFilter.setOnAction(_ -> applyFilters());

        researchFilter = new ComboBox<>();
        researchFilter.getItems().add(ALL_RESEARCHES);
        researchFilter.setValue(ALL_RESEARCHES);
        researchFilter.setOnAction(_ -> applyFilters());

        materialFilter = new ComboBox<>();
        materialFilter.getItems().add(ALL_MATERIALS);
        materialFilter.setValue(ALL_MATERIALS);
        materialFilter.setOnAction(_ -> applyFilters());

        resourceFilter = new ComboBox<>();
        resourceFilter.getItems().add(ALL_RESOURCES);
        resourceFilter.setValue(ALL_RESOURCES);
        resourceFilter.setOnAction(_ -> applyFilters());
        
        FlowPane filterPane = new FlowPane(10, 10);
        filterPane.setPadding(new Insets(5, 0, 5, 0));
        filterPane.getChildren().addAll(
                new Label("Tier:"), tierFilter,
                new Label("Type:"), typeFilter,
                new Label("Research:"), researchFilter,
                new Label("Material:"), materialFilter,
                new Label("Resource:"), resourceFilter
        );
        
        setupActionBar();

        tableView = createTableView();
        VBox.setVgrow(tableView, Priority.ALWAYS);

        getChildren().addAll(title, actionBar, filterPane, tableView);
        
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
        var researchValue = researchFilter.getValue();
        var materialValue = materialFilter.getValue();
        var resourceValue = resourceFilter.getValue();

        filteredItems.setPredicate(item -> matchesSearch(item, searchText)
                && matchesTier(item, tierValue)
                && matchesType(item, typeValue)
                && matchesResearch(item, researchValue)
                && matchesMaterial(item, materialValue)
                && matchesResource(item, resourceValue));
    }

    private static boolean matchesSearch(ItemDTO item, String searchText) {
        if (searchText == null || searchText.isEmpty()) return true;
        var filter = searchText.toLowerCase();
        return (item.code() != null && item.code().toLowerCase().contains(filter)) ||
                item.name().toLowerCase().contains(filter) ||
                item.type().toLowerCase().contains(filter) ||
                (item.researchName() != null && item.researchName().toLowerCase().contains(filter)) ||
                (item.materialNames() != null && item.materialNames().stream().anyMatch(m -> m.toLowerCase().contains(filter))) ||
                (item.resourceTypeNames() != null && item.resourceTypeNames().stream().anyMatch(r -> r.toLowerCase().contains(filter)));
    }

    private static boolean matchesTier(ItemDTO item, String tierValue) {
        if (tierValue == null || tierValue.equals(ALL_TIERS)) return true;
        return item.tier() == Integer.parseInt(tierValue.replace("Tier ", ""));
    }

    private static boolean matchesType(ItemDTO item, String typeValue) {
        if (typeValue == null || typeValue.equals(ALL_TYPES)) return true;
        return item.type().equals(typeValue);
    }

    private static boolean matchesResearch(ItemDTO item, String researchValue) {
        if (researchValue == null || researchValue.equals(ALL_RESEARCHES)) return true;
        return researchValue.equals(item.researchName());
    }

    private static boolean matchesMaterial(ItemDTO item, String materialValue) {
        if (materialValue == null || materialValue.equals(ALL_MATERIALS)) return true;
        return item.materialNames() != null && item.materialNames().contains(materialValue);
    }

    private static boolean matchesResource(ItemDTO item, String resourceValue) {
        if (resourceValue == null || resourceValue.equals(ALL_RESOURCES)) return true;
        return item.resourceTypeNames() != null && item.resourceTypeNames().contains(resourceValue);
    }

    private TableView<ItemDTO> createTableView() {
        TableView<ItemDTO> table = new TableView<>();
        sortedItems.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sortedItems);

        var idCol = new TableColumn<ItemDTO, Long>("ID");
        idCol.setCellValueFactory(cell -> new SimpleLongProperty(cell.getValue().id()).asObject());
        idCol.setPrefWidth(55);

        var codeCol = new TableColumn<ItemDTO, String>("Code");
        codeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().code()));
        codeCol.setPrefWidth(120);

        var nameCol = new TableColumn<ItemDTO, String>("Name");
        nameCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().name()));
        nameCol.setPrefWidth(170);

        var typeCol = new TableColumn<ItemDTO, String>("Type");
        typeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().type()));
        typeCol.setPrefWidth(110);

        var tierCol = new TableColumn<ItemDTO, Integer>("Tier");
        tierCol.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().tier()).asObject());
        tierCol.setPrefWidth(60);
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
        materialsCol.setPrefWidth(150);

        var resourceTypesCol = new TableColumn<ItemDTO, String>("Resource Types");
        resourceTypesCol.setCellValueFactory(cell -> {
            var names = cell.getValue().resourceTypeNames();
            return new SimpleStringProperty(names != null ? String.join(", ", names) : "");
        });
        resourceTypesCol.setPrefWidth(120);

        table.getColumns().addAll(List.of(idCol, codeCol, nameCol, typeCol, tierCol, researchCol, materialsCol, resourceTypesCol));

        table.getSelectionModel().selectedItemProperty().addListener((_, _, newSel) ->
                actionBar.setSelectionState(newSel != null));

        table.setRowFactory(_ -> {
            var row = new TableRow<ItemDTO>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) showEditDialog();
            });
            return row;
        });

        TableSortHelper.install(table);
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

        refreshCombo(typeFilter, ALL_TYPES, items.stream().map(ItemDTO::type).distinct().sorted().toList());
        refreshCombo(researchFilter, ALL_RESEARCHES, items.stream().map(ItemDTO::researchName).filter(s -> s != null && !s.isEmpty()).distinct().sorted().toList());
        refreshCombo(materialFilter, ALL_MATERIALS, items.stream().filter(i -> i.materialNames() != null).flatMap(i -> i.materialNames().stream()).distinct().sorted().toList());
        refreshCombo(resourceFilter, ALL_RESOURCES, items.stream().filter(i -> i.resourceTypeNames() != null).flatMap(i -> i.resourceTypeNames().stream()).distinct().sorted().toList());
    }

    private void refreshCombo(ComboBox<String> combo, String allLabel, java.util.List<String> values) {
        var current = combo.getValue();
        combo.getItems().clear();
        combo.getItems().add(allLabel);
        combo.getItems().addAll(values);
        combo.setValue(combo.getItems().contains(current) ? current : allLabel);
    }
}
