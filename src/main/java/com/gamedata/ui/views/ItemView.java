package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.ItemDTO;
import com.gamedata.service.ItemService;
import com.gamedata.service.MaterialService;
import com.gamedata.service.ResearchService;
import com.gamedata.service.ResourceTypeService;
import com.gamedata.ui.components.TableColumns;
import com.gamedata.ui.dialogs.ItemDialog;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;

import java.util.List;

public class ItemView extends AbstractCrudView<ItemDTO> {

    private static final String ALL_TIERS = "All Tiers";
    private static final String ALL_TYPES = "All Types";
    private static final String ALL_RESEARCHES = "All Researches";
    private static final String ALL_MATERIALS = "All Materials";
    private static final String ALL_RESOURCES = "All Resources";

    private final ItemService itemService;
    private final MaterialService materialService;
    private final ResourceTypeService resourceTypeService;
    private final ResearchService researchService;
    private final ComboBox<String> tierFilter;
    private final ComboBox<String> typeFilter;
    private final ComboBox<String> researchFilter;
    private final ComboBox<String> materialFilter;
    private final ComboBox<String> resourceFilter;

    public ItemView() {
        super("Items");
        this.itemService = SpringContext.getBean(ItemService.class);
        this.materialService = SpringContext.getBean(MaterialService.class);
        this.resourceTypeService = SpringContext.getBean(ResourceTypeService.class);
        this.researchService = SpringContext.getBean(ResearchService.class);

        tierFilter = buildFixedCombo(ALL_TIERS, "Tier 1", "Tier 2", "Tier 3", "Tier 4", "Tier 5", "Tier 6");
        typeFilter = buildFixedCombo(ALL_TYPES);
        researchFilter = buildFixedCombo(ALL_RESEARCHES);
        materialFilter = buildFixedCombo(ALL_MATERIALS);
        resourceFilter = buildFixedCombo(ALL_RESOURCES);

        FlowPane filterPane = new FlowPane(10, 10);
        filterPane.setPadding(new Insets(5, 0, 5, 0));
        filterPane.getChildren().addAll(
                new Label("Tier:"), tierFilter,
                new Label("Type:"), typeFilter,
                new Label("Research:"), researchFilter,
                new Label("Material:"), materialFilter,
                new Label("Resource:"), resourceFilter
        );

        initialize(filterPane);
    }

    private ComboBox<String> buildFixedCombo(String allLabel, String... extraValues) {
        var combo = new ComboBox<String>();
        combo.getItems().add(allLabel);
        combo.getItems().addAll(extraValues);
        combo.setValue(allLabel);
        combo.setOnAction(_ -> applyFilters());
        return combo;
    }

    @Override
    protected List<TableColumn<ItemDTO, ?>> createColumns() {
        return List.of(
                TableColumns.idColumn(ItemDTO::id),
                TableColumns.column("Code", 120, ItemDTO::code),
                TableColumns.column("Name", 170, ItemDTO::name),
                TableColumns.column("Type", 110, ItemDTO::type),
                TableColumns.tierColumn(ItemDTO::tier),
                TableColumns.column("Research", 150, ItemDTO::researchName),
                TableColumns.column("Materials", 150, i -> i.materialNames() != null ? String.join(", ", i.materialNames()) : ""),
                TableColumns.column("Resource Types", 120, i -> i.resourceTypeNames() != null ? String.join(", ", i.resourceTypeNames()) : ""));
    }

    @Override
    protected List<ItemDTO> loadItems() {
        return itemService.findAll();
    }

    @Override
    protected void afterRefresh() {
        rebuildCombo(typeFilter, ALL_TYPES, items.stream().map(ItemDTO::type).distinct().sorted().toList());
        rebuildCombo(researchFilter, ALL_RESEARCHES,
                items.stream().map(ItemDTO::researchName).filter(s -> s != null && !s.isEmpty()).distinct().sorted().toList());
        rebuildCombo(materialFilter, ALL_MATERIALS,
                items.stream().filter(i -> i.materialNames() != null).flatMap(i -> i.materialNames().stream()).distinct().sorted().toList());
        rebuildCombo(resourceFilter, ALL_RESOURCES,
                items.stream().filter(i -> i.resourceTypeNames() != null).flatMap(i -> i.resourceTypeNames().stream()).distinct().sorted().toList());
    }

    @Override
    protected Dialog<ItemDTO> buildDialog(ItemDTO existing) {
        return new ItemDialog(existing, materialService.findAll(), resourceTypeService.findAll(), researchService.findAll());
    }

    @Override
    protected Long idOf(ItemDTO item) {
        return item.id();
    }

    @Override
    protected String nameOf(ItemDTO item) {
        return item.name();
    }

    @Override
    protected String entityLabel() {
        return "Item";
    }

    @Override
    protected void applyFilters() {
        var filter = searchText() == null ? "" : searchText().toLowerCase();
        var tierValue = tierFilter.getValue();
        var typeValue = typeFilter.getValue();
        var researchValue = researchFilter.getValue();
        var materialValue = materialFilter.getValue();
        var resourceValue = resourceFilter.getValue();

        filteredItems.setPredicate(item -> matchesSearch(item, filter)
                && matchesTier(item, tierValue)
                && matchesType(item, typeValue)
                && matchesResearch(item, researchValue)
                && matchesMaterial(item, materialValue)
                && matchesResource(item, resourceValue));
    }

    private static boolean matchesSearch(ItemDTO item, String filter) {
        if (filter.isEmpty()) return true;
        return containsIgnoreCase(item.code(), filter) ||
                containsIgnoreCase(item.name(), filter) ||
                containsIgnoreCase(item.type(), filter) ||
                containsIgnoreCase(item.researchName(), filter) ||
                (item.materialNames() != null && item.materialNames().stream().anyMatch(m -> containsIgnoreCase(m, filter))) ||
                (item.resourceTypeNames() != null && item.resourceTypeNames().stream().anyMatch(r -> containsIgnoreCase(r, filter)));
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

    @Override
    protected void createItem(ItemDTO item) {
        itemService.create(item);
    }

    @Override
    protected void updateItem(ItemDTO item) {
        itemService.update(item);
    }

    @Override
    protected void deleteItem(ItemDTO item) {
        itemService.delete(item.id());
    }
}
