package com.gamedata.ui.components;

import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Tooltip;

import java.util.Map;

public final class ChartFactory {

    private ChartFactory() {
    }

    public static BarChart<String, Number> barChart(String title, String xLabel, String yLabel, String seriesName, Map<String, ? extends Number> data) {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel(xLabel);
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel(yLabel);

        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle(title);
        chart.setLegendVisible(false);

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName(seriesName);
        data.forEach((key, value) -> series.getData().add(new XYChart.Data<>(key, value)));
        chart.getData().add(series);

        addBarChartInteractivity(chart);
        return chart;
    }

    public static PieChart pieChart(String title, Map<String, Long> data) {
        PieChart chart = new PieChart();
        chart.setTitle(title);
        chart.setLegendVisible(true);
        data.forEach((name, count) -> {
            if (count > 0) {
                chart.getData().add(new PieChart.Data(name.concat(" (").concat(String.valueOf(count)).concat(")"), count));
            }
        });
        addPieChartInteractivity(chart);
        return chart;
    }

    public static PieChart tierPieChart(String title, Map<Integer, Long> tierCounts) {
        PieChart chart = new PieChart();
        chart.setTitle(title);
        chart.setLegendVisible(true);
        for (int tier = 1; tier <= 6; tier++) {
            long count = tierCounts.getOrDefault(tier, 0L);
            if (count > 0) {
                chart.getData().add(new PieChart.Data("Tier ".concat(String.valueOf(tier)).concat(" (").concat(String.valueOf(count)).concat(")"), count));
            }
        }
        addPieChartInteractivity(chart);
        return chart;
    }

    private static void addPieChartInteractivity(PieChart chart) {
        for (PieChart.Data data : chart.getData()) {
            Tooltip.install(data.getNode(), new Tooltip(data.getName().concat(": ").concat(String.valueOf((int) data.getPieValue()))));
            data.getNode().setOnMouseEntered(_ -> data.getNode().setStyle("-fx-opacity: 0.8;"));
            data.getNode().setOnMouseExited(_ -> data.getNode().setStyle("-fx-opacity: 1.0;"));
        }
    }

    private static void addBarChartInteractivity(BarChart<String, Number> chart) {
        for (XYChart.Series<String, Number> series : chart.getData()) {
            for (XYChart.Data<String, Number> data : series.getData()) {
                Tooltip.install(data.getNode(), new Tooltip(data.getXValue().concat(": ").concat(String.valueOf(data.getYValue()))));
                data.getNode().setOnMouseEntered(_ -> data.getNode().setStyle("-fx-opacity: 0.8;"));
                data.getNode().setOnMouseExited(_ -> data.getNode().setStyle("-fx-opacity: 1.0;"));
            }
        }
    }
}
