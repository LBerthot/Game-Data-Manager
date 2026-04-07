package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.SkillDTO;
import com.gamedata.domain.entity.SkillCategory;
import com.gamedata.service.SkillService;
import com.gamedata.ui.components.ActionBar;
import com.gamedata.ui.components.TableSortHelper;
import com.gamedata.ui.dialogs.SkillDialog;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

import java.util.Objects;

public class SkillView extends VBox implements RefreshableView {

    private final SkillService skillService;
    private final TableView<SkillDTO> tableView;
    private final ObservableList<SkillDTO> skills;
    private final FilteredList<SkillDTO> filteredSkills;
    private final SortedList<SkillDTO> sortedSkills;
    private final ActionBar actionBar;
    private final ComboBox<String> categoryFilter;

    public SkillView() {
        this.skillService = SpringContext.getBean(SkillService.class);
        this.skills = FXCollections.observableArrayList();
        this.filteredSkills = new FilteredList<>(skills, _ -> true);
        this.sortedSkills = new SortedList<>(filteredSkills);

        setPadding(new Insets(20));
        setSpacing(15);

        Label title = new Label("Skills");
        title.getStyleClass().add("content-header");

        actionBar = new ActionBar();
        categoryFilter = createCategoryFilter();
        setupActionBar();

        HBox filterBar = new HBox(10);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.getChildren().addAll(new Label("Category:"), categoryFilter);

        tableView = createTableView();
        VBox.setVgrow(tableView, Priority.ALWAYS);

        getChildren().addAll(title, actionBar, filterBar, tableView);
        
        refresh();
    }

    private ComboBox<String> createCategoryFilter() {
        ComboBox<String> combo = new ComboBox<>();
        combo.getItems().add("All");
        for (var cat : SkillCategory.values()) {
            combo.getItems().add(cat.getDisplayName());
        }
        combo.setValue("All");
        combo.setPrefWidth(150);
        return combo;
    }

    private void setupActionBar() {
        Runnable applyFilters = () -> filteredSkills.setPredicate(skill -> {
            var searchText = actionBar.getSearchField().getText();
            var selectedCategory = categoryFilter.getValue();

            boolean matchesSearch = searchText == null || searchText.isEmpty() ||
                    skill.name().toLowerCase().contains(searchText.toLowerCase()) ||
                    (skill.code() != null && skill.code().toLowerCase().contains(searchText.toLowerCase())) ||
                    (skill.description() != null && skill.description().toLowerCase().contains(searchText.toLowerCase()));

            boolean matchesCategory = "All".equals(selectedCategory) || selectedCategory == null ||
                    (skill.category() != null && Objects.equals(
                            resolveCategoryDisplayName(skill.category()), selectedCategory));

            return matchesSearch && matchesCategory;
        });

        actionBar.getSearchField().textProperty().addListener((_, _, _) -> applyFilters.run());
        categoryFilter.setOnAction(_ -> applyFilters.run());

        actionBar.getAddButton().setOnAction(_ -> showAddDialog());
        actionBar.getEditButton().setOnAction(_ -> showEditDialog());
        actionBar.getDeleteButton().setOnAction(_ -> deleteSelected());
        actionBar.getRefreshButton().setOnAction(_ -> refresh());
    }

    private String resolveCategoryDisplayName(String categoryName) {
        try {
            return SkillCategory.valueOf(categoryName).getDisplayName();
        } catch (IllegalArgumentException _) {
            return categoryName;
        }
    }

    private TableView<SkillDTO> createTableView() {
        TableView<SkillDTO> table = new TableView<>();
        sortedSkills.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sortedSkills);

        var idCol = new TableColumn<SkillDTO, Long>("ID");
        idCol.setCellValueFactory(cell -> new SimpleLongProperty(cell.getValue().id()).asObject());
        idCol.setPrefWidth(60);

        var codeCol = new TableColumn<SkillDTO, String>("Code");
        codeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().code()));
        codeCol.setPrefWidth(100);

        var nameCol = new TableColumn<SkillDTO, String>("Name");
        nameCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().name()));
        nameCol.setPrefWidth(200);

        var categoryCol = new TableColumn<SkillDTO, String>("Category");
        categoryCol.setCellValueFactory(cell -> {
            var cat = cell.getValue().category();
            return new SimpleStringProperty(cat != null ? resolveCategoryDisplayName(cat) : "");
        });
        categoryCol.setPrefWidth(120);

        var characCol = getDtoStringTableColumn();

        var abilitiesCol = new TableColumn<SkillDTO, Integer>("Abilities");
        abilitiesCol.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().abilityCount()).asObject());
        abilitiesCol.setPrefWidth(100);

        var actionsCol = new TableColumn<SkillDTO, Integer>("Actions");
        actionsCol.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().actionCount()).asObject());
        actionsCol.setPrefWidth(100);

        var colorCol = getSkillDTOStringTableColumn();

        table.getColumns().add(idCol);
        table.getColumns().add(codeCol);
        table.getColumns().add(nameCol);
        table.getColumns().add(categoryCol);
        table.getColumns().add(characCol);
        table.getColumns().add(abilitiesCol);
        table.getColumns().add(actionsCol);
        table.getColumns().add(colorCol);

        table.getSelectionModel().selectedItemProperty().addListener((_, _, newSel) ->
                actionBar.setSelectionState(newSel != null));

        table.setRowFactory(_ -> {
            var row = new TableRow<SkillDTO>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) showEditDialog();
            });
            return row;
        });

        TableSortHelper.install(table);
        return table;
    }

    private static TableColumn<SkillDTO, String> getDtoStringTableColumn() {
        var characCol = new TableColumn<SkillDTO, String>("Characteristics");
        characCol.setCellValueFactory(cell -> {
            var links = cell.getValue().characteristicLinks();
            if (links == null || links.isEmpty()) return new SimpleStringProperty("");
            return new SimpleStringProperty(links.stream()
                    .map(l -> "%s %.0f%%".formatted(l.characteristicCode(), l.weight()))
                    .reduce((a, b) -> a.concat(", ").concat(b))
                    .orElse(""));
        });
        characCol.setPrefWidth(180);
        return characCol;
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
