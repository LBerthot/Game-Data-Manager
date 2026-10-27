package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.ResourceTypeDTO;
import com.gamedata.service.ResourceTypeService;
import com.gamedata.ui.components.TableColumns;
import com.gamedata.ui.dialogs.ResourceTypeDialog;
import javafx.scene.control.Dialog;
import javafx.scene.control.TableColumn;

import java.util.List;

public class ResourceTypeView extends AbstractCrudView<ResourceTypeDTO> {

    private final ResourceTypeService resourceTypeService;

    public ResourceTypeView() {
        super("Resource Types");
        this.resourceTypeService = SpringContext.getBean(ResourceTypeService.class);
        initialize();
    }

    @Override
    protected List<TableColumn<ResourceTypeDTO, ?>> createColumns() {
        return List.of(
                TableColumns.idColumn(ResourceTypeDTO::id),
                TableColumns.column("Code", 120, ResourceTypeDTO::code),
                TableColumns.column("Name", 150, ResourceTypeDTO::name),
                TableColumns.doubleColumn("Durability", 100, ResourceTypeDTO::durability),
                TableColumns.doubleColumn("Weight", 100, ResourceTypeDTO::weight),
                TableColumns.doubleColumn("Inflammability", 130, ResourceTypeDTO::inflammability),
                TableColumns.doubleColumn("Decay Rate", 100, ResourceTypeDTO::decayRate),
                TableColumns.intColumn("Materials", 100, ResourceTypeDTO::materialCount));
    }

    @Override
    protected List<ResourceTypeDTO> loadItems() {
        return resourceTypeService.findAll();
    }

    @Override
    protected Dialog<ResourceTypeDTO> buildDialog(ResourceTypeDTO existing) {
        return new ResourceTypeDialog(existing);
    }

    @Override
    protected Long idOf(ResourceTypeDTO item) {
        return item.id();
    }

    @Override
    protected String nameOf(ResourceTypeDTO item) {
        return item.name();
    }

    @Override
    protected String entityLabel() {
        return "Resource Type";
    }

    @Override
    protected String deleteContentText() {
        return "This will also affect related materials. This action cannot be undone.";
    }

    @Override
    protected void applyFilters() {
        var filter = searchText() == null ? "" : searchText().toLowerCase();
        filteredItems.setPredicate(rt -> filter.isEmpty() ||
                containsIgnoreCase(rt.code(), filter) ||
                containsIgnoreCase(rt.name(), filter) ||
                containsIgnoreCase(rt.description(), filter));
    }

    @Override
    protected void createItem(ResourceTypeDTO item) {
        resourceTypeService.create(item);
    }

    @Override
    protected void updateItem(ResourceTypeDTO item) {
        resourceTypeService.update(item);
    }

    @Override
    protected void deleteItem(ResourceTypeDTO item) {
        resourceTypeService.delete(item.id());
    }
}
