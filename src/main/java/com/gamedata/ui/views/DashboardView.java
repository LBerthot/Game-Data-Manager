package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.service.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;

public class DashboardView extends VBox implements RefreshableView {

    private final ResearchService researchService;
    private final ItemService itemService;
    private final MaterialService materialService;
    private final ResourceTypeService resourceTypeService;
    private final SkillService skillService;
    private final CharacteristicService characteristicService;
    private final AbilityService abilityService;
    private final SkillActionService skillActionService;
    private final BalancingService balancingService;

    private Label researchCountLabel;
    private Label itemCountLabel;
    private Label materialCountLabel;
    private Label resourceTypeCountLabel;
    private Label skillCountLabel;
    private Label characteristicCountLabel;
    private Label abilityCountLabel;
    private Label actionCountLabel;
    private Label issueCountLabel;

    private Label overviewTitleLabel;
    private GridPane overviewGrid;
    private String currentOverviewType = "research";

    public DashboardView() {
        this.researchService = SpringContext.getBean(ResearchService.class);
        this.itemService = SpringContext.getBean(ItemService.class);
        this.materialService = SpringContext.getBean(MaterialService.class);
        this.resourceTypeService = SpringContext.getBean(ResourceTypeService.class);
        this.skillService = SpringContext.getBean(SkillService.class);
        this.characteristicService = SpringContext.getBean(CharacteristicService.class);
        this.abilityService = SpringContext.getBean(AbilityService.class);
        this.skillActionService = SpringContext.getBean(SkillActionService.class);
        this.balancingService = SpringContext.getBean(BalancingService.class);

        setPadding(new Insets(20));
        setSpacing(20);

        Label title = new Label("Dashboard");
        title.getStyleClass().add("content-header");

        FlowPane statsRow = createStatsRow();
        VBox recentActivity = createRecentActivitySection();

        getChildren().addAll(title, statsRow, recentActivity);
        
        refresh();
        updateOverview("research");
    }

    private FlowPane createStatsRow() {
        FlowPane flow = new FlowPane();
        flow.setHgap(20);
        flow.setVgap(20);
        flow.setPrefWrapLength(Double.MAX_VALUE);

        researchCountLabel = new Label("0");
        itemCountLabel = new Label("0");
        materialCountLabel = new Label("0");
        resourceTypeCountLabel = new Label("0");
        skillCountLabel = new Label("0");
        characteristicCountLabel = new Label("0");
        abilityCountLabel = new Label("0");
        actionCountLabel = new Label("0");
        issueCountLabel = new Label("0");

        flow.getChildren().addAll(
                createStatCard("Researches", researchCountLabel, "#4a9eff", "research"),
                createStatCard("Items", itemCountLabel, "#6c5ce7", "item"),
                createStatCard("Materials", materialCountLabel, "#00b894", "material"),
                createStatCard("Resource Types", resourceTypeCountLabel, "#fdcb6e", "resourceType"),
                createStatCard("Skills", skillCountLabel, "#74b9ff", "skill"),
                createStatCard("Characteristics", characteristicCountLabel, "#e17055", "characteristic"),
                createStatCard("Abilities", abilityCountLabel, "#00cec9", "ability"),
                createStatCard("Actions", actionCountLabel, "#a29bfe", "action"),
                createStatCard("Balance Issues", issueCountLabel, "#e74c3c", "issues")
        );

        return flow;
    }

    private VBox createStatCard(String label, Label valueLabel, String color, String type) {
        VBox card = new VBox(5);
        card.getStyleClass().add("stats-card");
        card.setAlignment(Pos.CENTER);
        card.setPrefWidth(150);
        card.setStyle("-fx-cursor: hand;");

        valueLabel.getStyleClass().add("stats-value");
        valueLabel.setStyle("-fx-text-fill: ".concat(color).concat(";"));

        Label nameLabel = new Label(label);
        nameLabel.getStyleClass().add("stats-label");

        card.getChildren().addAll(valueLabel, nameLabel);
        
        card.setOnMouseClicked(_ -> {
            if (!"issues".equals(type)) {
                updateOverview(type);
            }
        });
        
        return card;
    }

    private VBox createRecentActivitySection() {
        VBox section = new VBox(10);
        section.getStyleClass().add("card");
        VBox.setVgrow(section, Priority.ALWAYS);

        overviewTitleLabel = new Label("Quick Overview - Researches");
        overviewTitleLabel.getStyleClass().add("card-title");

        overviewGrid = new GridPane();
        overviewGrid.setHgap(20);
        overviewGrid.setVgap(10);

        ScrollPane scrollPane = new ScrollPane(overviewGrid);
        scrollPane.setFitToHeight(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.setStyle("-fx-background-color: transparent;");
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        section.getChildren().addAll(overviewTitleLabel, scrollPane);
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
            characteristicCountLabel.setText(String.valueOf(characteristicService.findAll().size()));
            abilityCountLabel.setText(String.valueOf(abilityService.findAll().size()));
            actionCountLabel.setText(String.valueOf(skillActionService.findAll().size()));
            issueCountLabel.setText(String.valueOf(balancingService.analyzeBalance().size()));

            updateOverview(currentOverviewType);
        } catch (Exception e) {
            // Silently handle - database might not be ready yet
        }
    }

    private void updateOverview(String type) {
        currentOverviewType = type;
        overviewGrid.getChildren().clear();

        switch (type) {
            case "research" -> showResearchOverview();
            case "item" -> showItemOverview();
            case "material" -> showMaterialOverview();
            case "skill" -> showSkillOverview();
            case "resourceType", "characteristic", "ability", "action" -> showSimpleOverview(type);
        }
    }

    private void showResearchOverview() {
        overviewTitleLabel.setText("Quick Overview - Researches");
        
        Label tierLabel = new Label("Distribution by tier:");
        tierLabel.setStyle("-fx-font-weight: bold;");
        overviewGrid.add(tierLabel, 0, 0, 2, 1);

        var tierCounts = balancingService.getResearchCountByTier();
        int row = 1;
        for (int tier = 1; tier <= 6; tier++) {
            Label tierName = new Label("Tier ".concat(String.valueOf(tier)).concat(":"));
            Label tierCount = new Label(String.valueOf(tierCounts.getOrDefault(tier, 0L)));
            overviewGrid.add(tierName, 0, row);
            overviewGrid.add(tierCount, 1, row);
            row++;
        }
        
        addWeightDistribution(row);
    }

    private void showItemOverview() {
        overviewTitleLabel.setText("Quick Overview - Items");
        
        Label tierLabel = new Label("Distribution by tier:");
        tierLabel.setStyle("-fx-font-weight: bold;");
        overviewGrid.add(tierLabel, 0, 0, 2, 1);

        var tierCounts = balancingService.getItemCountByTier();
        int row = 1;
        for (int tier = 1; tier <= 6; tier++) {
            Label tierName = new Label("Tier ".concat(String.valueOf(tier)).concat(":"));
            Label tierCount = new Label(String.valueOf(tierCounts.getOrDefault(tier, 0L)));
            overviewGrid.add(tierName, 0, row);
            overviewGrid.add(tierCount, 1, row);
            row++;
        }
        
        addTypeDistribution(row);
    }

    private void showMaterialOverview() {
        overviewTitleLabel.setText("Quick Overview - Materials");
        
        Label tierLabel = new Label("Distribution by tier:");
        tierLabel.setStyle("-fx-font-weight: bold;");
        overviewGrid.add(tierLabel, 0, 0, 2, 1);

        var tierCounts = materialService.findAll().stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        com.gamedata.domain.dto.MaterialDTO::tier, 
                        java.util.stream.Collectors.counting()));
        int row = 1;
        for (int tier = 1; tier <= 4; tier++) {
            Label tierName = new Label("Tier ".concat(String.valueOf(tier)).concat(":"));
            Label tierCount = new Label(String.valueOf(tierCounts.getOrDefault(tier, 0L)));
            overviewGrid.add(tierName, 0, row);
            overviewGrid.add(tierCount, 1, row);
            row++;
        }
    }

    private void showSkillOverview() {
        overviewTitleLabel.setText("Quick Overview - Skills");
        
        Label catLabel = new Label("Distribution by category:");
        catLabel.setStyle("-fx-font-weight: bold;");
        overviewGrid.add(catLabel, 0, 0, 2, 1);

        var catCounts = balancingService.getSkillCountByCategory();
        int row = 1;
        for (var entry : catCounts.entrySet()) {
            Label catName = new Label(entry.getKey().concat(":"));
            Label catCount = new Label(String.valueOf(entry.getValue()));
            overviewGrid.add(catName, 0, row);
            overviewGrid.add(catCount, 1, row);
            row++;
        }
    }

    private void showSimpleOverview(String type) {
        overviewTitleLabel.setText("Quick Overview - ".concat(capitalize(type)));
        
        Label infoLabel = new Label("Click on other cards for detailed distribution.");
        infoLabel.setStyle("-fx-font-style: italic;");
        overviewGrid.add(infoLabel, 0, 0, 2, 1);
    }

    private void addWeightDistribution(int startRow) {
        Label weightLabel = new Label("Distribution by weight:");
        weightLabel.setStyle("-fx-font-weight: bold;");
        overviewGrid.add(weightLabel, 0, startRow, 2, 1);

        var weightCounts = balancingService.getWeightDistribution();
        int row = startRow + 1;
        for (var entry : weightCounts.entrySet()) {
            Label weightName = new Label(entry.getKey().concat(":"));
            Label weightCount = new Label(String.valueOf(entry.getValue()));
            overviewGrid.add(weightName, 0, row);
            overviewGrid.add(weightCount, 1, row);
            row++;
        }
    }

    private void addTypeDistribution(int startRow) {
        Label typeLabel = new Label("Distribution by type:");
        typeLabel.setStyle("-fx-font-weight: bold;");
        overviewGrid.add(typeLabel, 0, startRow, 2, 1);

        var typeCounts = balancingService.getItemCountByType();
        int row = startRow + 1;
        for (var entry : typeCounts.entrySet()) {
            Label typeName = new Label(entry.getKey().concat(":"));
            Label typeCount = new Label(String.valueOf(entry.getValue()));
            overviewGrid.add(typeName, 0, row);
            overviewGrid.add(typeCount, 1, row);
            row++;
        }
    }

    private String capitalize(String str) {
        if (str == null || str.isEmpty()) return str;
        return str.substring(0, 1).toUpperCase() + str.substring(1);
    }
}
