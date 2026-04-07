package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.ResearchDTO;
import com.gamedata.service.ResearchService;
import com.gamedata.service.SkillService;
import com.gamedata.ui.components.ActionBar;
import com.gamedata.ui.components.TableSortHelper;
import com.gamedata.ui.components.TierBadge;
import com.gamedata.ui.dialogs.ResearchDialog;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

public class ResearchView extends VBox implements RefreshableView {

    private static final String ALL_TIERS = "All Tiers";
    private static final String ALL_SKILLS = "All Skills";

    private final ResearchService researchService;
    private final SkillService skillService;
    private final TableView<ResearchDTO> tableView;
    private final ObservableList<ResearchDTO> researches;
    private final FilteredList<ResearchDTO> filteredResearches;
    private final SortedList<ResearchDTO> sortedResearches;
    private final ActionBar actionBar;
    private final ComboBox<String> tierFilter;
    private final ComboBox<String> skillFilter;

    public ResearchView() {
        this.researchService = SpringContext.getBean(ResearchService.class);
        this.skillService = SpringContext.getBean(SkillService.class);
        this.researches = FXCollections.observableArrayList();
        this.filteredResearches = new FilteredList<>(researches, _ -> true);
        this.sortedResearches = new SortedList<>(filteredResearches);

        setPadding(new Insets(20));
        setSpacing(15);

        Label title = new Label("Researches");
        title.getStyleClass().add("content-header");

        actionBar = new ActionBar();

        tierFilter = new ComboBox<>();
        tierFilter.getItems().addAll(ALL_TIERS, "Tier 1", "Tier 2", "Tier 3", "Tier 4", "Tier 5", "Tier 6");
        tierFilter.setValue(ALL_TIERS);
        tierFilter.setOnAction(_ -> applyFilters());

        skillFilter = new ComboBox<>();
        skillFilter.getItems().add(ALL_SKILLS);
        skillFilter.setValue(ALL_SKILLS);
        skillFilter.setOnAction(_ -> applyFilters());
        
        HBox filterBar = new HBox(10);
        filterBar.getChildren().addAll(new Label("Tier:"), tierFilter, new Label("Skill:"), skillFilter);
        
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
        var skillValue = skillFilter.getValue();

        filteredResearches.setPredicate(r -> matchesSearch(r, searchText)
                && matchesTier(r, tierValue)
                && matchesSkill(r, skillValue));
    }

    private static boolean matchesSearch(ResearchDTO r, String searchText) {
        if (searchText == null || searchText.isEmpty()) return true;
        var filter = searchText.toLowerCase();
        return (r.code() != null && r.code().toLowerCase().contains(filter)) ||
                r.name().toLowerCase().contains(filter) ||
                (r.skillName() != null && r.skillName().toLowerCase().contains(filter));
    }

    private static boolean matchesTier(ResearchDTO r, String tierValue) {
        if (tierValue == null || tierValue.equals(ALL_TIERS)) return true;
        return r.tier() == Integer.parseInt(tierValue.replace("Tier ", ""));
    }

    private static boolean matchesSkill(ResearchDTO r, String skillValue) {
        if (skillValue == null || skillValue.equals(ALL_SKILLS)) return true;
        return skillValue.equals(r.skillName());
    }

    private TableView<ResearchDTO> createTableView() {
        TableView<ResearchDTO> table = new TableView<>();
        sortedResearches.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sortedResearches);

        var idCol = new TableColumn<ResearchDTO, Long>("ID");
        idCol.setCellValueFactory(cell -> new SimpleLongProperty(cell.getValue().id()).asObject());
        idCol.setMinWidth(50);
        idCol.setPrefWidth(60);

        var codeCol = new TableColumn<ResearchDTO, String>("Code");
        codeCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().code()));
        codeCol.setMinWidth(80);
        codeCol.setPrefWidth(120);

        var nameCol = new TableColumn<ResearchDTO, String>("Name");
        nameCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().name()));
        nameCol.setMinWidth(100);
        nameCol.setPrefWidth(200);

        var tierCol = getResearchDTOIntegerTableColumn();

        var skillCol = new TableColumn<ResearchDTO, String>("Skill");
        skillCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().skillName()));
        skillCol.setMinWidth(80);
        skillCol.setPrefWidth(120);

        var prereqCol = new TableColumn<ResearchDTO, Integer>("Prerequisites");
        prereqCol.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().prerequisiteIds().size()).asObject());
        prereqCol.setMinWidth(100);
        prereqCol.setPrefWidth(110);

        var itemsCol = new TableColumn<ResearchDTO, Integer>("Items");
        itemsCol.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().unlockedItemCount()).asObject());
        itemsCol.setMinWidth(60);
        itemsCol.setPrefWidth(80);

        var weightCol = new TableColumn<ResearchDTO, Double>("Weight");
        weightCol.setCellValueFactory(cell -> new SimpleDoubleProperty(cell.getValue().gameplayWeight()).asObject());
        weightCol.setMinWidth(70);
        weightCol.setPrefWidth(80);

        table.getColumns().addAll(List.of(idCol, codeCol, nameCol, tierCol, skillCol, prereqCol, itemsCol, weightCol));

        table.getSelectionModel().selectedItemProperty().addListener((_, _, newSel) ->
                actionBar.setSelectionState(newSel != null));

        table.setRowFactory(_ -> {
            var row = new TableRow<ResearchDTO>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) showEditDialog();
            });
            return row;
        });

        TableSortHelper.install(table);
        return table;
    }

    private static TableColumn<ResearchDTO, Integer> getResearchDTOIntegerTableColumn() {
        var tierCol = new TableColumn<ResearchDTO, Integer>("Tier");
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
        new ResearchDialog(null, skillService.findAll(), researchService.findAll())
                .showAndWait().ifPresent(dto -> {
                    researchService.create(dto);
                    refresh();
                });
    }

    private void showEditDialog() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        new ResearchDialog(selected, skillService.findAll(), researchService.findAll())
                .showAndWait().ifPresent(dto -> {
                    researchService.update(dto);
                    refresh();
                });
    }

    private void deleteSelected() {
        var selected = tableView.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        var confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Research");
        confirm.setHeaderText("Delete %s?".formatted(selected.name()));
        confirm.setContentText("This will also remove it from prerequisites of other researches.");

        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(_ -> {
                    researchService.delete(selected.id());
                    refresh();
                });
    }

    @Override
    public void refresh() {
        researches.clear();
        researches.addAll(researchService.findAll());
        
        var currentSkill = skillFilter.getValue();
        skillFilter.getItems().clear();
        skillFilter.getItems().add(ALL_SKILLS);
        researches.stream()
                .map(ResearchDTO::skillName)
                .filter(s -> s != null && !s.isEmpty())
                .distinct()
                .sorted()
                .forEach(skillFilter.getItems()::add);
        skillFilter.setValue(skillFilter.getItems().contains(currentSkill) ? currentSkill : ALL_SKILLS);
    }
}
