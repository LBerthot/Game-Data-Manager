package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.service.BalancingService;
import com.gamedata.service.BalancingService.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Map;

@Slf4j
public class AnalysisView extends VBox implements RefreshableView {
    private final BalancingService balancingService;
    private final VBox statsContainer;
    private final VBox issuesContainer;
    private final HBox chartsContainer;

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

        chartsContainer = new HBox(20);
        chartsContainer.setAlignment(Pos.TOP_LEFT);

        issuesContainer = new VBox(10);
        issuesContainer.getStyleClass().add("card");
        VBox.setVgrow(issuesContainer, Priority.ALWAYS);

        ScrollPane scrollPane = new ScrollPane();
        scrollPane.setFitToWidth(true);
        scrollPane.setContent(new VBox(20, statsContainer, chartsContainer, issuesContainer));
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        getChildren().addAll(title, toolbar, scrollPane);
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
            addStatRow(grid, 2, "Avg. Gameplay Weight", String.format("%.2f", stats.averageGameplayWeight()));
            addStatRow(grid, 3, "Avg. Items per Research", String.format("%.2f", stats.averageItemsPerResearch()));
            addStatRow(grid, 4, "Avg. Prerequisites", String.format("%.2f", stats.averagePrerequisites()));
            addStatRow(grid, 5, "Isolated Researches", String.valueOf(stats.isolatedResearches()));
            addStatRow(grid, 6, "Orphan Items", String.valueOf(stats.orphanItems()));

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
            VBox leftCharts = new VBox(15);
            VBox rightCharts = new VBox(15);
            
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

            leftCharts.getChildren().addAll(tierChart, itemTierChart);
            rightCharts.getChildren().addAll(typeChart, weightChart);
            chartsContainer.getChildren().addAll(leftCharts, rightCharts);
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

            TableColumn<BalanceIssue, String> messageCol = new TableColumn<>("Description");
            messageCol.setCellValueFactory(cellData -> 
                    new javafx.beans.property.SimpleStringProperty(cellData.getValue().message()));
            messageCol.setPrefWidth(500);

            TableColumn<BalanceIssue, String> entityCol = new TableColumn<>("Entity");
            entityCol.setCellValueFactory(cellData -> 
                    new javafx.beans.property.SimpleStringProperty(cellData.getValue().entityType()));
            entityCol.setPrefWidth(100);

            issueTable.getColumns().addAll(typeCol, messageCol, entityCol);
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

    private TableColumn<BalanceIssue, String> getBalanceIssueStringTableColumn() {
        TableColumn<BalanceIssue, String> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().type().name()));
        typeCol.setPrefWidth(150);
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
                        case "ISOLATED_RESEARCH" -> "#fdcb6e";
                        case "ORPHAN_ITEM" -> "#74b9ff";
                        case "TIER_GAP", "TIER_PREREQUISITE_VIOLATION" -> "#e74c3c";
                        case "OVERPOWERED", "HIGH_WEIGHT" -> "#e67e22";
                        case "ITEM_TIER_GAP" -> "#9b59b6";
                        default -> "#ffffff";
                    };
                    setStyle("-fx-text-fill: ".concat(color).concat("; -fx-font-weight: bold;"));
                }
            }
        });
        return typeCol;
    }
}
