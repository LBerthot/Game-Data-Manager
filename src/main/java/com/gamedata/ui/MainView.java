package com.gamedata.ui;

import com.gamedata.ui.views.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.layout.*;

public class MainView extends BorderPane {

    private final StackPane contentArea;
    private Button activeButton;

    private final DashboardView dashboardView;
    private final ResearchView researchView;
    private final ItemView itemView;
    private final MaterialView materialView;
    private final ResourceTypeView resourceTypeView;
    private final SkillView skillView;
    private final CharacteristicView characteristicView;
    private final AbilityView abilityView;
    private final ActionView actionView;
    private final TechTreeView techTreeView;
    private final AnalysisView analysisView;

    public MainView() {
        getStyleClass().add("main-container");

        dashboardView = new DashboardView();
        researchView = new ResearchView();
        itemView = new ItemView();
        materialView = new MaterialView();
        resourceTypeView = new ResourceTypeView();
        skillView = new SkillView();
        characteristicView = new CharacteristicView();
        abilityView = new AbilityView();
        actionView = new ActionView();
        techTreeView = new TechTreeView();
        analysisView = new AnalysisView();

        VBox sidebar = createSidebar();
        contentArea = new StackPane();
        contentArea.getStyleClass().add("content-area");

        setLeft(sidebar);
        setCenter(contentArea);

        showView(dashboardView);
    }

    private VBox createSidebar() {
        VBox sidebarBox = new VBox();
        sidebarBox.getStyleClass().add("sidebar");

        Label title = new Label("Game Data");
        title.getStyleClass().add("sidebar-title");

        Button dashboardBtn = createNavButton("Dashboard", dashboardView);
        dashboardBtn.getStyleClass().add("active");
        activeButton = dashboardBtn;

        Separator sep1 = new Separator();
        sep1.setPadding(new Insets(10, 0, 10, 0));

        Label dataLabel = new Label("Data Management");
        dataLabel.getStyleClass().add("label-subtitle");
        dataLabel.setPadding(new Insets(10, 10, 5, 10));

        Button researchBtn = createNavButton("Researches", researchView);
        Button itemBtn = createNavButton("Items", itemView);
        Button materialBtn = createNavButton("Materials", materialView);
        Button resourceTypeBtn = createNavButton("Resource Types", resourceTypeView);
        Button skillBtn = createNavButton("Skills", skillView);
        Button characteristicBtn = createNavButton("Characteristics", characteristicView);
        Button abilityBtn = createNavButton("Abilities", abilityView);
        Button actionBtn = createNavButton("Actions", actionView);

        Separator sep2 = new Separator();
        sep2.setPadding(new Insets(10, 0, 10, 0));

        Label analysisLabel = new Label("Analysis");
        analysisLabel.getStyleClass().add("label-subtitle");
        analysisLabel.setPadding(new Insets(10, 10, 5, 10));

        Button techTreeBtn = createNavButton("Tech Tree", techTreeView);
        Button analysisBtn = createNavButton("Balancing", analysisView);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        HBox themeSelector = createThemeSelector();

        sidebarBox.getChildren().addAll(
                title,
                dashboardBtn,
                sep1,
                dataLabel,
                researchBtn,
                itemBtn,
                materialBtn,
                resourceTypeBtn,
                skillBtn,
                characteristicBtn,
                abilityBtn,
                actionBtn,
                sep2,
                analysisLabel,
                techTreeBtn,
                analysisBtn,
                spacer,
                themeSelector
        );

        return sidebarBox;
    }

    private HBox createThemeSelector() {
        HBox container = new HBox(10);
        container.getStyleClass().add("theme-selector");
        container.setAlignment(Pos.CENTER_LEFT);
        container.setPadding(new Insets(10));

        Label label = new Label("Theme:");
        label.getStyleClass().add("theme-selector-label");

        ComboBox<ThemeManager.Theme> themeCombo = new ComboBox<>();
        themeCombo.getItems().addAll(ThemeManager.Theme.values());
        themeCombo.setValue(ThemeManager.getInstance().getCurrentTheme());
        themeCombo.setOnAction(_ -> {
            var selected = themeCombo.getValue();
            if (selected != null) {
                ThemeManager.getInstance().setTheme(selected);
            }
        });

        container.getChildren().addAll(label, themeCombo);
        return container;
    }

    private Button createNavButton(String text, Node targetView) {
        Button button = new Button(text);
        button.getStyleClass().add("sidebar-button");
        button.setMaxWidth(Double.MAX_VALUE);

        button.setOnAction(_ -> {
            if (activeButton != null) {
                activeButton.getStyleClass().remove("active");
            }
            button.getStyleClass().add("active");
            activeButton = button;
            showView(targetView);
        });

        return button;
    }

    private void showView(Node view) {
        contentArea.getChildren().clear();
        contentArea.getChildren().add(view);
        
        if (view instanceof RefreshableView refreshable) {
            refreshable.refresh();
        }
    }
}
