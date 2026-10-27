package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.MaterialDTO;
import com.gamedata.service.MaterialService;
import com.gamedata.service.ResourceTypeService;
import com.gamedata.ui.components.TableColumns;
import com.gamedata.ui.dialogs.MaterialDialog;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

import java.util.List;

public class MaterialView extends AbstractCrudView<MaterialDTO> {

    private static final String ALL_TIERS = "All Tiers";
    private static final String ALL_RESOURCE_TYPES = "All Resource Types";

    private final MaterialService materialService;
    private final ResourceTypeService resourceTypeService;
    private final ComboBox<String> tierFilter;
    private final ComboBox<String> resourceTypeFilter;

    public MaterialView() {
        super("Materials");
        this.materialService = SpringContext.getBean(MaterialService.class);
        this.resourceTypeService = SpringContext.getBean(ResourceTypeService.class);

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

        initialize(filterBar);
    }

    @Override
    protected List<TableColumn<MaterialDTO, ?>> createColumns() {
        return List.of(
                TableColumns.idColumn(MaterialDTO::id),
                TableColumns.column("Code", 120, MaterialDTO::code),
                TableColumns.column("Name", 200, MaterialDTO::name),
                TableColumns.tierColumn(MaterialDTO::tier),
                TableColumns.column("Resource Type", 200, MaterialDTO::resourceTypeName));
    }

    @Override
    protected List<MaterialDTO> loadItems() {
        return materialService.findAll();
    }

    @Override
    protected void afterRefresh() {
        rebuildCombo(resourceTypeFilter, ALL_RESOURCE_TYPES, items.stream()
                .map(MaterialDTO::resourceTypeName)
                .filter(s -> s != null && !s.isEmpty())
                .distinct()
                .sorted()
                .toList());
    }

    @Override
    protected Dialog<MaterialDTO> buildDialog(MaterialDTO existing) {
        return new MaterialDialog(existing, resourceTypeService.findAll());
    }

    @Override
    protected Long idOf(MaterialDTO item) {
        return item.id();
    }

    @Override
    protected String nameOf(MaterialDTO item) {
        return item.name();
    }

    @Override
    protected String entityLabel() {
        return "Material";
    }

    @Override
    protected void applyFilters() {
        var filter = searchText() == null ? "" : searchText().toLowerCase();
        var tierValue = tierFilter.getValue();
        var rtValue = resourceTypeFilter.getValue();

        filteredItems.setPredicate(m -> {
            boolean matchesSearch = filter.isEmpty() || containsIgnoreCase(m.code(), filter) ||
                    containsIgnoreCase(m.name(), filter) || containsIgnoreCase(m.resourceTypeName(), filter);
            boolean matchesTier = tierValue == null || tierValue.equals(ALL_TIERS) || m.tier() == Integer.parseInt(tierValue.replace("Tier ", ""));
            boolean matchesRt = rtValue == null || rtValue.equals(ALL_RESOURCE_TYPES) || rtValue.equals(m.resourceTypeName());
            return matchesSearch && matchesTier && matchesRt;
        });
    }

    @Override
    protected void createItem(MaterialDTO item) {
        materialService.create(item);
    }

    @Override
    protected void updateItem(MaterialDTO item) {
        materialService.update(item);
    }

    @Override
    protected void deleteItem(MaterialDTO item) {
        materialService.delete(item.id());
    }
}
