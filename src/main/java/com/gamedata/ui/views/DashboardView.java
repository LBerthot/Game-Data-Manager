package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.service.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.*;

public class DashboardView extends VBox implements RefreshableView {

    private final ResearchService researchService;
    private final ItemService itemService;
    private final MaterialService materialService;
    private final ResourceTypeService resourceTypeService;
    private final SkillService skillService;
    private final BalancingService balancingService;

    private Label researchCountLabel;
    private Label itemCountLabel;
    private Label materialCountLabel;
    private Label resourceTypeCountLabel;
    private Label skillCountLabel;
    private Label issueCountLabel;

    public DashboardView() {
        this.researchService = SpringContext.getBean(ResearchService.class);
        this.itemService = SpringContext.getBean(ItemService.class);
        this.materialService = SpringContext.getBean(MaterialService.class);
        this.resourceTypeService = SpringContext.getBean(ResourceTypeService.class);
        this.skillService = SpringContext.getBean(SkillService.class);
        this.balancingService = SpringContext.getBean(BalancingService.class);

        setPadding(new Insets(20));
        setSpacing(20);

        Label title = new Label("Dashboard");
        title.getStyleClass().add("content-header");

        HBox statsRow = createStatsRow();
        VBox recentActivity = createRecentActivitySection();

        getChildren().addAll(title, statsRow, recentActivity);
        
        refresh();
    }

    private HBox createStatsRow() {
        HBox row = new HBox(20);
        row.setAlignment(Pos.CENTER_LEFT);

        researchCountLabel = new Label("0");
        itemCountLabel = new Label("0");
        materialCountLabel = new Label("0");
        resourceTypeCountLabel = new Label("0");
        skillCountLabel = new Label("0");
        issueCountLabel = new Label("0");

        row.getChildren().addAll(
                createStatCard("Researches", researchCountLabel, "#4a9eff"),
                createStatCard("Items", itemCountLabel, "#6c5ce7"),
                createStatCard("Materials", materialCountLabel, "#00b894"),
                createStatCard("Resource Types", resourceTypeCountLabel, "#fdcb6e"),
                createStatCard("Skills", skillCountLabel, "#74b9ff"),
                createStatCard("Balance Issues", issueCountLabel, "#e74c3c")
        );

        return row;
    }

    private VBox createStatCard(String label, Label valueLabel, String color) {
        VBox card = new VBox(5);
        card.getStyleClass().add("stats-card");
        card.setAlignment(Pos.CENTER);
        card.setPrefWidth(150);

        valueLabel.getStyleClass().add("stats-value");
        valueLabel.setStyle("-fx-text-fill: ".concat(color).concat(";"));

        Label nameLabel = new Label(label);
        nameLabel.getStyleClass().add("stats-label");

        card.getChildren().addAll(valueLabel, nameLabel);
        return card;
    }

    private VBox createRecentActivitySection() {
        VBox section = new VBox(10);
        section.getStyleClass().add("card");
        VBox.setVgrow(section, Priority.ALWAYS);

        Label sectionTitle = new Label("Quick Overview");
        sectionTitle.getStyleClass().add("card-title");

        GridPane grid = new GridPane();
        grid.setHgap(20);
        grid.setVgap(10);

        Label tierLabel = new Label("Research distribution by tier:");
        tierLabel.setStyle("-fx-font-weight: bold;");
        grid.add(tierLabel, 0, 0, 2, 1);

        for (int tier = 1; tier <= 6; tier++) {
            Label tierName = new Label("Tier ".concat(String.valueOf(tier)).concat(":"));
            Label tierCount = new Label("0");
            tierCount.setId("tier-".concat(String.valueOf(tier)).concat("-count"));
            grid.add(tierName, 0, tier);
            grid.add(tierCount, 1, tier);
        }

        section.getChildren().addAll(sectionTitle, grid);
        return section;
    }

    @Override
    public void refresh() {
        try {
            researchCountLabel.setText(String.valueOf(researchService.findAll().size()));
            itemCountLabel.setText(String.valueOf(itemService.findAll().size()));
            materialCountLabel.setText(String.valueOf(materialService.findAll().size()));
            resourceTypeCountLabel.setText(String.valueOf(resourceTypeService.findAll().size()));
            skillCountLabel.setText(String.valueOf(skillService.findAll().size()));
            issueCountLabel.setText(String.valueOf(balancingService.analyzeBalance().size()));

            var tierCounts = balancingService.getResearchCountByTier();
            for (int tier = 1; tier <= 6; tier++) {
                Label tierCountLabel = (Label) lookup("#tier-".concat(String.valueOf(tier)).concat("-count"));
                if (tierCountLabel != null) {
                    tierCountLabel.setText(String.valueOf(tierCounts.getOrDefault(tier, 0L)));
                }
            }
        } catch (Exception e) {
            // Silently handle - database might not be ready yet
        }
    }
}
