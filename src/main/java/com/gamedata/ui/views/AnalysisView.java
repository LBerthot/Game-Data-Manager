package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.service.BalancingService;
import com.gamedata.service.BalancingService.*;
import com.gamedata.ui.components.ChartFactory;
import com.gamedata.ui.components.IssueTypeColors;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.Text;
import lombok.extern.slf4j.Slf4j;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
public class AnalysisView extends VBox implements RefreshableView {

    private static final String[] WEIGHT_BUCKETS = {"0", "1-10", "11-25", "26-50", "50+"};
    private static final int LEVEL_BUCKET_SIZE = 10;
    private static final int MAX_ABILITY_LEVEL = 91;

    private final BalancingService balancingService;
    private final VBox statsContainer;
    private final VBox issuesContainer;
    private final FlowPane chartsContainer;

    public AnalysisView() {
        this.balancingService = SpringContext.getBean(BalancingService.class);

        setPadding(new Insets(20));
        setSpacing(20);

        Label title = new Label("Game Balancing Analysis");
        title.getStyleClass().add("content-header");

        HBox toolbar = new HBox(10);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        Button refreshBtn = new Button("Refresh Analysis");
        refreshBtn.getStyleClass().addAll("button", "button-primary");
        refreshBtn.setOnAction(_ -> refresh());
        toolbar.getChildren().add(refreshBtn);

        statsContainer = new VBox(10);
        statsContainer.getStyleClass().add("card");

        chartsContainer = new FlowPane();
        chartsContainer.setHgap(15);
        chartsContainer.setVgap(15);
        chartsContainer.setPadding(new Insets(10));

        issuesContainer = new VBox(10);
        issuesContainer.getStyleClass().add("card");
        VBox.setVgrow(issuesContainer, Priority.ALWAYS);

        TabPane tabPane = getTabPane();
        VBox.setVgrow(tabPane, Priority.ALWAYS);

        getChildren().addAll(title, toolbar, tabPane);
    }

    private TabPane getTabPane() {
        ScrollPane statsScroll = new ScrollPane(statsContainer);
        statsScroll.setFitToWidth(true);

        ScrollPane chartsScroll = new ScrollPane(chartsContainer);
        chartsScroll.setFitToWidth(true);

        ScrollPane issuesScroll = new ScrollPane(issuesContainer);
        issuesScroll.setFitToWidth(true);

        Tab statsTab = new Tab("Statistics", statsScroll);
        statsTab.setClosable(false);
        Tab chartsTab = new Tab("Graphs", chartsScroll);
        chartsTab.setClosable(false);
        Tab issuesTab = new Tab("Balance Issues", issuesScroll);
        issuesTab.setClosable(false);

        return new TabPane(statsTab, chartsTab, issuesTab);
    }

    @Override
    public void refresh() {
        refreshStats();
        refreshCharts();
        refreshIssues();
    }

    private void refreshStats() {
        statsContainer.getChildren().clear();

        Label statsTitle = new Label("Statistics Overview");
        statsTitle.getStyleClass().add("card-title");

        try {
            BalanceStatistics stats = balancingService.getStatistics();

            GridPane grid = new GridPane();
            grid.setHgap(30);
            grid.setVgap(10);

            addStatRow(grid, 0, "Total Researches", String.valueOf(stats.totalResearches()));
            addStatRow(grid, 1, "Total Items", String.valueOf(stats.totalItems()));
            addStatRow(grid, 2, "Total Skills", String.valueOf(stats.totalSkills()));
            addStatRow(grid, 3, "Total Characteristics", String.valueOf(stats.totalCharacteristics()));
            addStatRow(grid, 4, "Total Abilities", String.valueOf(stats.totalAbilities()));
            addStatRow(grid, 5, "Total Actions", String.valueOf(stats.totalActions()));
            addStatRow(grid, 6, "Avg. Gameplay Weight", String.format("%.2f", stats.averageGameplayWeight()));
            addStatRow(grid, 7, "Avg. Items per Research", String.format("%.2f", stats.averageItemsPerResearch()));
            addStatRow(grid, 8, "Avg. Prerequisites", String.format("%.2f", stats.averagePrerequisites()));
            addStatRow(grid, 9, "Isolated Researches", String.valueOf(stats.isolatedResearches()));
            addStatRow(grid, 10, "Orphan Items", String.valueOf(stats.orphanItems()));

            statsContainer.getChildren().addAll(statsTitle, grid);
        } catch (Exception e) {
            log.error("Failed to load statistics", e);
            statsContainer.getChildren().addAll(statsTitle, new Label("Unable to load statistics: ".concat(e.getMessage())));
        }
    }

    private void addStatRow(GridPane grid, int row, String label, String value) {
        Label labelNode = new Label(label.concat(":"));
        labelNode.setStyle("-fx-font-weight: bold;");
        Label valueNode = new Label(value);
        valueNode.setStyle("-fx-text-fill: #4a9eff;");
        grid.add(labelNode, 0, row);
        grid.add(valueNode, 1, row);
    }

    private void refreshCharts() {
        chartsContainer.getChildren().clear();

        try {
            PieChart tierChart = ChartFactory.tierPieChart(
                    "Research Distribution by Tier",
                    balancingService.getResearchCountByTier());
            tierChart.setPrefSize(350, 250);

            BarChart<String, Number> typeChart = ChartFactory.barChart(
                    "Items by Type", "Item Type", "Count", "Items",
                    balancingService.getItemCountByType());
            typeChart.setPrefSize(400, 250);

            BarChart<String, Number> weightChart = ChartFactory.barChart(
                    "Research Weight Distribution", "Weight Range", "Count", "Researches",
                    orderedWeightDistribution());
            weightChart.setPrefSize(400, 250);

            PieChart itemTierChart = ChartFactory.tierPieChart(
                    "Item Distribution by Tier",
                    balancingService.getItemCountByTier());
            itemTierChart.setPrefSize(350, 250);

            BarChart<String, Number> materialUsageChart = ChartFactory.barChart(
                    "Material Usage in Items", "Material", "Items Using", "Usage",
                    balancingService.getMaterialUsageCount());
            materialUsageChart.setPrefSize(400, 250);

            BarChart<String, Number> charCoverageChart = ChartFactory.barChart(
                    "Characteristic Coverage", "Characteristic", "Skills", "Skills per Characteristic",
                    balancingService.getSkillCountPerCharacteristic());
            charCoverageChart.setPrefSize(400, 250);

            BarChart<String, Number> abilityChart = ChartFactory.barChart(
                    "Ability Completeness per Skill", "Skill", "Completeness (%)", "% Abilities",
                    balancingService.getAbilityCompletenessPerSkill());
            abilityChart.setPrefSize(500, 300);
            abilityChart.getXAxis().setTickLabelRotation(45);

            BarChart<String, Number> actionCountChart = ChartFactory.barChart(
                    "Actions per Skill", "Skill", "Actions", "Actions",
                    balancingService.getActionCountPerSkill());
            actionCountChart.setPrefSize(400, 250);

            BarChart<String, Number> avgXpChart = ChartFactory.barChart(
                    "Avg XP per Skill (70% ratio)", "Skill", "Avg Skill XP (70%)", "Avg Skill XP",
                    balancingService.getAvgSkillXpPerSkill());
            avgXpChart.setPrefSize(400, 250);

            BarChart<String, Number> actionCountCharChart = ChartFactory.barChart(
                    "Actions per Characteristic", "Characteristic", "Actions", "Actions",
                    balancingService.getActionCountPerCharacteristic());
            actionCountCharChart.setPrefSize(400, 250);

            BarChart<String, Number> avgCharXpChart = ChartFactory.barChart(
                    "Average Characteristic XP (30% of base)", "Characteristic", "Avg Char XP (30%)", "Avg Char XP",
                    balancingService.getAvgCharacteristicXpPerCharacteristic());
            avgCharXpChart.setPrefSize(400, 250);

            BarChart<String, Number> abilityLevelChart = ChartFactory.barChart(
                    "Ability Unlock Level Distribution", "Level Range", "Abilities", "Abilities",
                    abilityLevelRanges());
            abilityLevelChart.setPrefSize(400, 250);

            chartsContainer.getChildren().addAll(
                    tierChart, typeChart, weightChart, itemTierChart,
                    materialUsageChart, charCoverageChart, abilityChart, actionCountChart, avgXpChart,
                    actionCountCharChart, avgCharXpChart, abilityLevelChart);
        } catch (Exception e) {
            log.error("Failed to load charts", e);
            chartsContainer.getChildren().add(new Label("Unable to load charts: ".concat(e.getMessage())));
        }
    }

    private Map<String, Long> orderedWeightDistribution() {
        Map<String, Long> weightDist = balancingService.getWeightDistribution();
        Map<String, Long> ordered = new LinkedHashMap<>();
        for (String range : WEIGHT_BUCKETS) {
            ordered.put(range, weightDist.getOrDefault(range, 0L));
        }
        return ordered;
    }

    private Map<String, Long> abilityLevelRanges() {
        var levelCounts = balancingService.getAbilityCountPerUnlockLevel();
        Map<String, Long> ranges = new LinkedHashMap<>();
        for (int start = 1; start <= MAX_ABILITY_LEVEL; start += LEVEL_BUCKET_SIZE) {
            long count = levelCounts.getOrDefault(start, 0L);
            if (count > 0) {
                ranges.put("%d-%d".formatted(start, start + LEVEL_BUCKET_SIZE - 1), count);
            }
        }
        return ranges;
    }

    private void refreshIssues() {
        issuesContainer.getChildren().clear();

        Label issuesTitle = new Label("Balance Issues");
        issuesTitle.getStyleClass().add("card-title");

        try {
            List<BalanceIssue> issues = balancingService.analyzeBalance();

            if (issues.isEmpty()) {
                Label noIssues = new Label("No balance issues detected!");
                noIssues.setStyle("-fx-text-fill: #00b894; -fx-font-size: 14px;");
                issuesContainer.getChildren().addAll(issuesTitle, noIssues);
                return;
            }

            TableView<BalanceIssue> issueTable = new TableView<>();
            issueTable.getColumns().add(typeColumn());
            issueTable.getColumns().add(descriptionColumn());
            issueTable.getColumns().add(entityColumn());
            issueTable.getItems().addAll(issues);
            issueTable.setPrefHeight(300);

            Label countLabel = new Label(String.valueOf(issues.size()).concat(" issue(s) found"));
            countLabel.setStyle("-fx-text-fill: #e74c3c;");

            issuesContainer.getChildren().addAll(issuesTitle, countLabel, issueTable);
        } catch (Exception e) {
            log.error("Failed to analyze balance", e);
            issuesContainer.getChildren().addAll(issuesTitle, new Label("Unable to analyze balance: ".concat(e.getMessage())));
        }
    }

    private TableColumn<BalanceIssue, String> typeColumn() {
        TableColumn<BalanceIssue, String> col = new TableColumn<>("Type");
        col.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().type().name()));
        col.setPrefWidth(300);
        col.setCellFactory(_ -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item.replace("_", " "));
                    String color = IssueTypeColors.of(BalanceIssueType.valueOf(item));
                    setStyle("-fx-text-fill: ".concat(color).concat("; -fx-font-weight: bold;"));
                }
            }
        });
        return col;
    }

    private TableColumn<BalanceIssue, String> descriptionColumn() {
        TableColumn<BalanceIssue, String> col = new TableColumn<>("Description");
        col.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().message()));
        col.setPrefWidth(475);
        col.setCellFactory(_ -> {
            TableCell<BalanceIssue, String> cell = new TableCell<>() {
                private final Text text = new Text(); {
                    text.wrappingWidthProperty().bind(col.widthProperty().subtract(10));
                    setGraphic(text);
                }
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    text.setText(empty || item == null ? null : item);
                }
            };
            cell.setPrefHeight(Control.USE_COMPUTED_SIZE);
            return cell;
        });
        return col;
    }

    private TableColumn<BalanceIssue, String> entityColumn() {
        TableColumn<BalanceIssue, String> col = new TableColumn<>("Entity");
        col.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().entityType()));
        col.setPrefWidth(120);
        return col;
    }
}
