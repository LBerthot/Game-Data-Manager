package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.SkillDTO;
import com.gamedata.service.SkillService;
import com.gamedata.ui.components.ActionBar;
import com.gamedata.ui.dialogs.SkillDialog;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

public class SkillView extends VBox implements RefreshableView {

    private final SkillService skillService;
    private final TableView<SkillDTO> tableView;
    private final ObservableList<SkillDTO> skills;
    private final FilteredList<SkillDTO> filteredSkills;
    private final ActionBar actionBar;

    public SkillView() {
        this.skillService = SpringContext.getBean(SkillService.class);
        this.skills = FXCollections.observableArrayList();
        this.filteredSkills = new FilteredList<>(skills, _ -> true);

        setPadding(new Insets(20));
        setSpacing(15);

        Label title = new Label("Skills");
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
            filteredSkills.setPredicate(skill -> {
                if (newVal == null || newVal.isEmpty()) return true;
                var filter = newVal.toLowerCase();
                return skill.name().toLowerCase().contains(filter) ||
                        (skill.description() != null && skill.description().toLowerCase().contains(filter));
            })
        );

        actionBar.getAddButton().setOnAction(_ -> showAddDialog());
        actionBar.getEditButton().setOnAction(_ -> showEditDialog());
        actionBar.getDeleteButton().setOnAction(_ -> deleteSelected());
        actionBar.getRefreshButton().setOnAction(_ -> refresh());
    }

    private TableView<SkillDTO> createTableView() {
        TableView<SkillDTO> table = new TableView<>();
        table.setItems(filteredSkills);

        var idCol = new TableColumn<SkillDTO, Long>("ID");
        idCol.setCellValueFactory(cell -> new SimpleLongProperty(cell.getValue().id()).asObject());
        idCol.setPrefWidth(60);

        var nameCol = new TableColumn<SkillDTO, String>("Name");
        nameCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().name()));
        nameCol.setPrefWidth(200);

        var descCol = new TableColumn<SkillDTO, String>("Description");
        descCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().description()));
        descCol.setPrefWidth(350);

        var colorCol = getSkillDTOStringTableColumn();

        table.getColumns().addAll(idCol, nameCol, descCol, colorCol);

        table.getSelectionModel().selectedItemProperty().addListener((_, _, newSel) ->
                actionBar.setSelectionState(newSel != null));

        table.setRowFactory(_ -> {
            var row = new TableRow<SkillDTO>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) showEditDialog();
            });
            return row;
        });

        return table;
    }

    private static TableColumn<SkillDTO, String> getSkillDTOStringTableColumn() {
        var colorCol = new TableColumn<SkillDTO, String>("Color");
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
        new SkillDialog(null).showAndWait().ifPresent(dto -> {
            skillService.create(dto);
            refresh();
        });
    }

    private void showEditDialog() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        new SkillDialog(selected).showAndWait().ifPresent(dto -> {
            skillService.update(dto);
            refresh();
        });
    }

    private void deleteSelected() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        var confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Skill");
        confirm.setHeaderText("Delete %s?".formatted(selected.name()));
        confirm.setContentText("This action cannot be undone.");

        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(_ -> {
                    skillService.delete(selected.id());
                    refresh();
                });
    }

    @Override
    public void refresh() {
        skills.clear();
        skills.addAll(skillService.findAll());
    }
}
