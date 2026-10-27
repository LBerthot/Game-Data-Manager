package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.CharacteristicDTO;
import com.gamedata.service.CharacteristicService;
import com.gamedata.ui.components.TableColumns;
import com.gamedata.ui.dialogs.CharacteristicDialog;
import javafx.scene.control.Dialog;
import javafx.scene.control.TableColumn;

import java.util.List;

public class CharacteristicView extends AbstractCrudView<CharacteristicDTO> {

    private final CharacteristicService characteristicService;

    public CharacteristicView() {
        super("Characteristics");
        this.characteristicService = SpringContext.getBean(CharacteristicService.class);
        initialize();
    }

    @Override
    protected List<TableColumn<CharacteristicDTO, ?>> createColumns() {
        return List.of(
                TableColumns.idColumn(CharacteristicDTO::id),
                TableColumns.column("Code", 80, CharacteristicDTO::code),
                TableColumns.column("Name", 200, CharacteristicDTO::name),
                TableColumns.colorColumn(80, CharacteristicDTO::color),
                TableColumns.intColumn("Linked Skills", 100, CharacteristicDTO::linkedSkillCount),
                TableColumns.intColumn("Actions", 80, CharacteristicDTO::linkedActionCount),
                TableColumns.intColumn("Abilities", 80, CharacteristicDTO::linkedAbilityCount));
    }

    @Override
    protected List<CharacteristicDTO> loadItems() {
        return characteristicService.findAll();
    }

    @Override
    protected Dialog<CharacteristicDTO> buildDialog(CharacteristicDTO existing) {
        return new CharacteristicDialog(existing);
    }

    @Override
    protected Long idOf(CharacteristicDTO item) {
        return item.id();
    }

    @Override
    protected String nameOf(CharacteristicDTO item) {
        return item.name();
    }

    @Override
    protected String entityLabel() {
        return "Characteristic";
    }

    @Override
    protected String deleteHeaderText(CharacteristicDTO item) {
        return "Delete %s (%s)?".formatted(item.name(), item.code());
    }

    @Override
    protected void applyFilters() {
        var filter = searchText() == null ? "" : searchText().toLowerCase();
        filteredItems.setPredicate(c -> filter.isEmpty() ||
                containsIgnoreCase(c.code(), filter) ||
                containsIgnoreCase(c.name(), filter) ||
                containsIgnoreCase(c.description(), filter));
    }

    @Override
    protected void createItem(CharacteristicDTO item) {
        characteristicService.create(item);
    }

    @Override
    protected void updateItem(CharacteristicDTO item) {
        characteristicService.update(item);
    }

    @Override
    protected void deleteItem(CharacteristicDTO item) {
        characteristicService.delete(item.id());
    }
}
