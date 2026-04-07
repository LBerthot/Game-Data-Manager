package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.CharacteristicDTO;
import com.gamedata.service.CharacteristicService;
import com.gamedata.ui.components.ActionBar;
import com.gamedata.ui.components.TableSortHelper;
import com.gamedata.ui.dialogs.CharacteristicDialog;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

public class CharacteristicView extends VBox implements RefreshableView {

    private final CharacteristicService characteristicService;
    private final TableView<CharacteristicDTO> tableView;
    private final ObservableList<CharacteristicDTO> characteristics;
    private final FilteredList<CharacteristicDTO> filteredCharacteristics;
    private final SortedList<CharacteristicDTO> sortedCharacteristics;
    private final ActionBar actionBar;

    public CharacteristicView() {
        this.characteristicService = SpringContext.getBean(CharacteristicService.class);
        this.characteristics = FXCollections.observableArrayList();
        this.filteredCharacteristics = new FilteredList<>(characteristics, _ -> true);
        this.sortedCharacteristics = new SortedList<>(filteredCharacteristics);

        setPadding(new Insets(20));
        setSpacing(15);

        Label title = new Label("Characteristics");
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
            filteredCharacteristics.setPredicate(charac -> {
                if (newVal == null || newVal.isEmpty()) return true;
                var filter = newVal.toLowerCase();
                return charac.code().toLowerCase().contains(filter) ||
                        charac.name().toLowerCase().contains(filter) ||
                        (charac.description() != null && charac.description().toLowerCase().contains(filter));
            })
        );

        actionBar.getAddButton().setOnAction(_ -> showAddDialog());
        actionBar.getEditButton().setOnAction(_ -> showEditDialog());
        actionBar.getDeleteButton().setOnAction(_ -> deleteSelected());
        actionBar.getRefreshButton().setOnAction(_ -> refresh());
    }

    private TableView<CharacteristicDTO> createTableView() {
        TableView<CharacteristicDTO> table = new TableView<>();
        sortedCharacteristics.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sortedCharacteristics);

        var idCol = new TableColumn<CharacteristicDTO, Long>("ID");
        idCol.setCellValueFactory(cell -> new SimpleLongProperty(cell.getValue().id()).asObject());
        idCol.setPrefWidth(60);

        var codeCol = new TableColumn<CharacteristicDTO, String>("Code");
        codeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().code()));
        codeCol.setPrefWidth(80);

        var nameCol = new TableColumn<CharacteristicDTO, String>("Name");
        nameCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().name()));
        nameCol.setPrefWidth(200);

        var colorCol = createColorColumn();

        var linkedCol = new TableColumn<CharacteristicDTO, Integer>("Linked Skills");
        linkedCol.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().linkedSkillCount()).asObject());
        linkedCol.setPrefWidth(100);

        var linkedActionsCol = new TableColumn<CharacteristicDTO, Integer>("Actions");
        linkedActionsCol.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().linkedActionCount()).asObject());
        linkedActionsCol.setPrefWidth(80);

        var linkedAbilitiesCol = new TableColumn<CharacteristicDTO, Integer>("Abilities");
        linkedAbilitiesCol.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().linkedAbilityCount()).asObject());
        linkedAbilitiesCol.setPrefWidth(80);

        table.getColumns().add(idCol);
        table.getColumns().add(codeCol);
        table.getColumns().add(nameCol);
        table.getColumns().add(colorCol);
        table.getColumns().add(linkedCol);
        table.getColumns().add(linkedActionsCol);
        table.getColumns().add(linkedAbilitiesCol);

        table.getSelectionModel().selectedItemProperty().addListener((_, _, newSel) ->
                actionBar.setSelectionState(newSel != null));

        table.setRowFactory(_ -> {
            var row = new TableRow<CharacteristicDTO>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) showEditDialog();
            });
            return row;
        });

        TableSortHelper.install(table);
        return table;
    }

    private static TableColumn<CharacteristicDTO, String> createColorColumn() {
        var colorCol = new TableColumn<CharacteristicDTO, String>("Color");
        colorCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().color()));
        colorCol.setPrefWidth(80);
        colorCol.setCellFactory(_ -> new TableCell<>() {
            @Override
            protected void updateItem(String colorHex, boolean empty) {
                super.updateItem(colorHex, empty);
                if (empty || colorHex == null) {
                    setGraphic(null);
                } else {
                    var colorRect = new Rectangle(50, 20);
                    colorRect.setFill(Color.web(colorHex));
                    colorRect.setArcWidth(5);
                    colorRect.setArcHeight(5);
                    setGraphic(colorRect);
                }
            }
        });
        return colorCol;
    }

    private void showAddDialog() {
        new CharacteristicDialog(null).showAndWait().ifPresent(dto -> {
            characteristicService.create(dto);
            refresh();
        });
    }

    private void showEditDialog() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        new CharacteristicDialog(selected).showAndWait().ifPresent(dto -> {
            characteristicService.update(dto);
            refresh();
        });
    }

    private void deleteSelected() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        var confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Characteristic");
        confirm.setHeaderText("Delete %s (%s)?".formatted(selected.name(), selected.code()));
        confirm.setContentText("This action cannot be undone.");

        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(_ -> {
                    characteristicService.delete(selected.id());
                    refresh();
                });
    }

    @Override
    public void refresh() {
        characteristics.clear();
        characteristics.addAll(characteristicService.findAll());
    }
}
