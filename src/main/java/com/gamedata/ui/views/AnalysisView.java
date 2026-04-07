package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.service.BalancingService;
import com.gamedata.service.BalancingService.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.Text;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Map;

@Slf4j
public class AnalysisView extends VBox implements RefreshableView {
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
            PieChart tierChart = createTierDistributionChart();
            tierChart.setPrefSize(350, 250);
            addChartInteractivity(tierChart);

            BarChart<String, Number> typeChart = createItemTypeChart();
            typeChart.setPrefSize(400, 250);
            addBarChartInteractivity(typeChart);
            
            BarChart<String, Number> weightChart = createWeightDistributionChart();
            weightChart.setPrefSize(400, 250);
            addBarChartInteractivity(weightChart);
            
            PieChart itemTierChart = createItemTierDistributionChart();
            itemTierChart.setPrefSize(350, 250);
            addChartInteractivity(itemTierChart);

            BarChart<String, Number> materialUsageChart = createMaterialUsageChart();
            materialUsageChart.setPrefSize(400, 250);
            addBarChartInteractivity(materialUsageChart);

            BarChart<String, Number> charCoverageChart = createCharacteristicCoverageChart();
            charCoverageChart.setPrefSize(400, 250);
            addBarChartInteractivity(charCoverageChart);

            BarChart<String, Number> abilityChart = createAbilityCompletenessChart();
            abilityChart.setPrefSize(500, 300);
            abilityChart.getXAxis().setTickLabelRotation(45);
            addBarChartInteractivity(abilityChart);

            BarChart<String, Number> actionCountChart = createActionCountPerSkillChart();
            actionCountChart.setPrefSize(400, 250);
            addBarChartInteractivity(actionCountChart);

            BarChart<String, Number> avgXpChart = createAvgSkillXpPerSkillChart();
            avgXpChart.setPrefSize(400, 250);
            addBarChartInteractivity(avgXpChart);

            BarChart<String, Number> actionCountCharChart = createActionCountPerCharacteristicChart();
            actionCountCharChart.setPrefSize(400, 250);
            addBarChartInteractivity(actionCountCharChart);

            BarChart<String, Number> avgCharXpChart = createAvgCharacteristicXpChart();
            avgCharXpChart.setPrefSize(400, 250);
            addBarChartInteractivity(avgCharXpChart);

            BarChart<String, Number> abilityLevelChart = createAbilityLevelDistributionChart();
            abilityLevelChart.setPrefSize(400, 250);
            addBarChartInteractivity(abilityLevelChart);

            chartsContainer.getChildren().addAll(
                    tierChart, typeChart, weightChart, itemTierChart,
                    materialUsageChart, charCoverageChart, abilityChart, actionCountChart, avgXpChart,
                    actionCountCharChart, avgCharXpChart, abilityLevelChart);
        } catch (Exception e) {
            log.error("Failed to load charts", e);
            chartsContainer.getChildren().add(new Label("Unable to load charts: ".concat(e.getMessage())));
        }
    }
    
    private void addChartInteractivity(PieChart chart) {
        for (PieChart.Data data : chart.getData()) {
            Tooltip tooltip = new Tooltip(data.getName().concat(": ").concat (String.valueOf(data.getPieValue())));
            Tooltip.install(data.getNode(), tooltip);
            data.getNode().setOnMouseEntered(_ -> data.getNode().setStyle("-fx-opacity: 0.8;"));
            data.getNode().setOnMouseExited(_ -> data.getNode().setStyle("-fx-opacity: 1.0;"));
        }
    }
    
    private void addBarChartInteractivity(BarChart<String, Number> chart) {
        for (XYChart.Series<String, Number> series : chart.getData()) {
            for (XYChart.Data<String, Number> data : series.getData()) {
                Tooltip tooltip = new Tooltip(data.getXValue().concat(": ").concat(String.valueOf(data.getYValue())));
                Tooltip.install(data.getNode(), tooltip);
                data.getNode().setOnMouseEntered(_ -> data.getNode().setStyle("-fx-opacity: 0.8;"));
                data.getNode().setOnMouseExited(_ -> data.getNode().setStyle("-fx-opacity: 1.0;"));
            }
        }
    }

    private PieChart createTierDistributionChart() {
        PieChart chart = new PieChart();
        chart.setTitle("Research Distribution by Tier");

        Map<Integer, Long> tierCounts = balancingService.getResearchCountByTier();
        for (int tier = 1; tier <= 6; tier++) {
            long count = tierCounts.getOrDefault(tier, 0L);
            if (count > 0) {
                chart.getData().add(new PieChart.Data("Tier ".concat(String.valueOf(tier)).concat(" (").concat(String.valueOf(count)).concat(")"), count));
            }
        }

        chart.setLegendVisible(true);
        return chart;
    }

    private BarChart<String, Number> createItemTypeChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Item Type");

        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Count");

        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Items by Type");

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Items");

        Map<String, Long> typeCounts = balancingService.getItemCountByType();
        typeCounts.forEach((type, count) -> 
                series.getData().add(new XYChart.Data<>(type, count)));

        chart.getData().add(series);
        chart.setLegendVisible(false);
        return chart;
    }
    
    private BarChart<String, Number> createWeightDistributionChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Weight Range");

        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Count");

        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Research Weight Distribution");

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Researches");

        Map<String, Long> weightDist = balancingService.getWeightDistribution();
        String[] order = {"0", "1-10", "11-25", "26-50", "50+"};
        for (String range : order) {
            long count = weightDist.getOrDefault(range, 0L);
            series.getData().add(new XYChart.Data<>(range, count));
        }

        chart.getData().add(series);
        chart.setLegendVisible(false);
        return chart;
    }
    
    private PieChart createItemTierDistributionChart() {
        PieChart chart = new PieChart();
        chart.setTitle("Item Distribution by Tier");

        Map<Integer, Long> tierCounts = balancingService.getItemCountByTier();
        for (int tier = 1; tier <= 6; tier++) {
            long count = tierCounts.getOrDefault(tier, 0L);
            if (count > 0) {
                chart.getData().add(new PieChart.Data("Tier ".concat(String.valueOf(tier)).concat(" (").concat(String.valueOf(count)).concat(")"), count));
            }
        }

        chart.setLegendVisible(true);
        return chart;
    }

    private BarChart<String, Number> createCharacteristicCoverageChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Characteristic");

        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Skills");

        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Characteristic Coverage");

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Skills per Characteristic");

        Map<String, Long> charCounts = balancingService.getSkillCountPerCharacteristic();
        charCounts.forEach((code, count) ->
                series.getData().add(new XYChart.Data<>(code, count)));

        chart.getData().add(series);
        chart.setLegendVisible(false);
        return chart;
    }

    private BarChart<String, Number> createAbilityCompletenessChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Skill");

        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Completeness (%)");

        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Ability Completeness per Skill");

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("% Abilities");

        Map<String, Double> completeness = balancingService.getAbilityCompletenessPerSkill();
        completeness.forEach((skill, pct) ->
                series.getData().add(new XYChart.Data<>(skill, pct)));

        chart.getData().add(series);
        chart.setLegendVisible(false);
        return chart;
    }

    private BarChart<String, Number> createActionCountPerSkillChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Skill");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Actions");
        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Actions per Skill");
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Actions");
        balancingService.getActionCountPerSkill().forEach((skill, count) ->
                series.getData().add(new XYChart.Data<>(skill, count)));
        chart.getData().add(series);
        chart.setLegendVisible(false);
        return chart;
    }

    private BarChart<String, Number> createAvgSkillXpPerSkillChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Skill");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Avg Skill XP (70%)");
        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Avg XP per Skill (70% ratio)");
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Avg Skill XP");
        balancingService.getAvgSkillXpPerSkill().forEach((skill, avg) ->
                series.getData().add(new XYChart.Data<>(skill, avg)));
        chart.getData().add(series);
        chart.setLegendVisible(false);
        return chart;
    }

    private BarChart<String, Number> createActionCountPerCharacteristicChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Characteristic");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Actions");
        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Actions per Characteristic");
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Actions");
        balancingService.getActionCountPerCharacteristic().forEach((code, count) ->
                series.getData().add(new XYChart.Data<>(code, count)));
        chart.getData().add(series);
        chart.setLegendVisible(false);
        return chart;
    }

    private BarChart<String, Number> createAvgCharacteristicXpChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Characteristic");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Avg Char XP (30%)");
        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Average Characteristic XP (30% of base)");
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Avg Char XP");
        balancingService.getAvgCharacteristicXpPerCharacteristic().forEach((code, avg) ->
                series.getData().add(new XYChart.Data<>(code, avg)));
        chart.getData().add(series);
        chart.setLegendVisible(false);
        return chart;
    }

    private BarChart<String, Number> createMaterialUsageChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Material");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Items Using");
        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Material Usage in Items");
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Usage");
        balancingService.getMaterialUsageCount().forEach((mat, count) ->
                series.getData().add(new XYChart.Data<>(mat, count)));
        chart.getData().add(series);
        chart.setLegendVisible(false);
        return chart;
    }

    private BarChart<String, Number> createAbilityLevelDistributionChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Level Range");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Abilities");
        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Ability Unlock Level Distribution");
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Abilities");
        var levelCounts = balancingService.getAbilityCountPerUnlockLevel();
        for (int start = 1; start <= 91; start += 10) {
            long count = levelCounts.getOrDefault(start, 0L);
            if (count > 0) {
                series.getData().add(new XYChart.Data<>("%d-%d".formatted(start, start + 9), count));
            }
        }
        chart.getData().add(series);
        chart.setLegendVisible(false);
        return chart;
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

            TableColumn<BalanceIssue, String> typeCol = getBalanceIssueStringTableColumn();

            TableColumn<BalanceIssue, String> messageCol = getIssueStringTableColumn();

            TableColumn<BalanceIssue, String> entityCol = new TableColumn<>("Entity");
            entityCol.setCellValueFactory(cellData -> 
                    new javafx.beans.property.SimpleStringProperty(cellData.getValue().entityType()));
            entityCol.setPrefWidth(120);

            issueTable.getColumns().add(typeCol);
            issueTable.getColumns().add(messageCol);
            issueTable.getColumns().add(entityCol);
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

    private static TableColumn<BalanceIssue, String> getIssueStringTableColumn() {
        TableColumn<BalanceIssue, String> messageCol = new TableColumn<>("Description");
        messageCol.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().message()));
        messageCol.setPrefWidth(475);
        messageCol.setCellFactory(_ -> {
            TableCell<BalanceIssue, String> cell = new TableCell<>() {
                private final Text text = new Text();
                {
                    text.wrappingWidthProperty().bind(messageCol.widthProperty().subtract(10));
                    setGraphic(text);
                }
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        text.setText(null);
                    } else {
                        text.setText(item);
                    }
                }
            };
            cell.setPrefHeight(Control.USE_COMPUTED_SIZE);
            return cell;
        });
        return messageCol;
    }

    private TableColumn<BalanceIssue, String> getBalanceIssueStringTableColumn() {
        TableColumn<BalanceIssue, String> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().type().name()));
        typeCol.setPrefWidth(300);
        typeCol.setCellFactory(_ -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item.replace("_", " "));
                    String color = switch (item) {
                        case "ISOLATED_RESEARCH", "RESEARCH_NO_SKILL" -> "#fdcb6e";
                        case "ORPHAN_ITEM", "ITEM_NO_MATERIALS" -> "#74b9ff";
                        case "TIER_GAP", "TIER_PREREQUISITE_VIOLATION" -> "#e74c3c";
                        case "OVERPOWERED", "HIGH_WEIGHT" -> "#e67e22";
                        case "ITEM_TIER_GAP" -> "#9b59b6";
                        case "SKILL_NO_CHARACTERISTICS", "SKILL_NO_CATEGORY",
                             "SKILL_NO_ABILITIES", "SKILL_NO_ACTIONS",
                             "SKILL_CHARACTERISTICS_WEIGHT_INVALID",
                             "SKILL_TOO_MANY_CHARACTERISTICS",
                             "SKILL_INCOMPLETE_ABILITIES", "SKILL_ABILITY_LEVEL_GAP",
                             "SKILL_TOO_FEW_ACTIONS",
                             "SKILL_XP_PROGRESSION_FAST", "SKILL_XP_PROGRESSION_SLOW" -> "#00cec9";
                        case "UNUSED_CHARACTERISTIC", "CHARACTERISTIC_OVERUSED",
                             "CHARACTERISTIC_UNDERUSED",
                             "CHARACTERISTIC_NO_ABILITIES", "CHARACTERISTIC_ABILITY_OVERLOADED",
                             "CHARACTERISTIC_ABILITY_UNDERLOADED",
                             "CHARACTERISTIC_NO_ACTIONS", "CHARACTERISTIC_ACTION_OVERLOADED",
                             "CHARACTERISTIC_ACTION_UNDERLOADED",
                             "CHARACTERISTIC_TOO_FEW_ACTIONS",
                             "CHARACTERISTIC_XP_PROGRESSION_FAST",
                             "CHARACTERISTIC_XP_PROGRESSION_SLOW" -> "#6c5ce7";
                        case "ACTION_NO_DISTRIBUTION", "ACTION_DISTRIBUTION_INVALID",
                             "ACTION_NO_XP", "ACTION_DISTRIBUTION_UNLINKED_CHAR",
                             "SKILL_XP_IMBALANCE", "ACTION_XP_TOO_HIGH_FOR_FREQUENCY",
                             "ACTION_XP_RATE_TOO_HIGH", "ACTION_XP_RATE_TOO_LOW" -> "#fd79a8";
                        case "CATEGORY_EMPTY", "CATEGORY_IMBALANCED" -> "#ffeaa7";
                        default -> "#ffffff";
                    };
                    setStyle("-fx-text-fill: ".concat(color).concat("; -fx-font-weight: bold;"));
                }
            }
        });
        return typeCol;
    }
}
