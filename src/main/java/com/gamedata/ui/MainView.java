package com.gamedata.ui;

import com.gamedata.ui.components.ContextBar;
import com.gamedata.ui.components.ExportImportBar;
import com.gamedata.ui.views.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.layout.*;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public class MainView extends BorderPane {

    private final StackPane contentArea;
    private final Map<String, Node> views = new HashMap<>();
    private final ContextBar contextBar;
    private Node currentView;
    private Button activeButton;

    public MainView() {
        getStyleClass().add("main-container");

        VBox sidebar = createSidebar();
        contentArea = new StackPane();
        contentArea.getStyleClass().add("content-area");

        contextBar = new ContextBar(this::refreshAllViews);
        var topRow = new BorderPane();
        topRow.setLeft(new ExportImportBar(this::refreshCurrentView));
        topRow.setRight(contextBar);
        topRow.getStyleClass().add("top-bar");
        setTop(topRow);
        setLeft(sidebar);
        setCenter(contentArea);

        showView("dashboard", DashboardView::new);
    }

    /** Context switched: every instantiated view reloads against the new active version. */
    private void refreshAllViews() {
        contextBar.refresh();
        views.values().forEach(view -> {
            if (view instanceof RefreshableView refreshable) {
                refreshable.refresh();
            }
        });
    }

    private VBox createSidebar() {
        VBox sidebarBox = new VBox();
        sidebarBox.getStyleClass().add("sidebar");

        Label title = new Label("Game Data");
        title.getStyleClass().add("sidebar-title");

        Button dashboardBtn = createNavButton("Dashboard", "dashboard", DashboardView::new);
        dashboardBtn.getStyleClass().add("active");
        activeButton = dashboardBtn;

        Button versionsBtn = createNavButton("Versions", "versions", () -> new VersionsView(this::refreshAllViews));

        Separator sep1 = new Separator();
        sep1.setPadding(new Insets(10, 0, 10, 0));

        Label dataLabel = new Label("Data Management");
        dataLabel.getStyleClass().add("label-subtitle");
        dataLabel.setPadding(new Insets(10, 10, 5, 10));

        Button researchBtn = createNavButton("Researches", "research", ResearchView::new);
        Button itemBtn = createNavButton("Items", "item", ItemView::new);
        Button materialBtn = createNavButton("Materials", "material", MaterialView::new);
        Button resourceTypeBtn = createNavButton("Resource Types", "resourceType", ResourceTypeView::new);
        Button skillBtn = createNavButton("Skills", "skill", SkillView::new);
        Button characteristicBtn = createNavButton("Characteristics", "characteristic", CharacteristicView::new);
        Button abilityBtn = createNavButton("Abilities", "ability", AbilityView::new);
        Button actionBtn = createNavButton("Actions", "action", ActionView::new);

        Separator sep2 = new Separator();
        sep2.setPadding(new Insets(10, 0, 10, 0));

        Label analysisLabel = new Label("Analysis");
        analysisLabel.getStyleClass().add("label-subtitle");
        analysisLabel.setPadding(new Insets(10, 10, 5, 10));

        Button techTreeBtn = createNavButton("Tech Tree", "techTree", TechTreeView::new);
        Button analysisBtn = createNavButton("Balancing", "analysis", AnalysisView::new);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        HBox themeSelector = createThemeSelector();

        sidebarBox.getChildren().addAll(
                title,
                dashboardBtn,
                versionsBtn,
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

    private Button createNavButton(String text, String key, Supplier<Node> viewFactory) {
        Button button = new Button(text);
        button.getStyleClass().add("sidebar-button");
        button.setMaxWidth(Double.MAX_VALUE);

        button.setOnAction(_ -> {
            if (activeButton != null) {
                activeButton.getStyleClass().remove("active");
            }
            button.getStyleClass().add("active");
            activeButton = button;
            showView(key, viewFactory);
        });

        return button;
    }

    private void showView(String key, Supplier<Node> viewFactory) {
        var view = views.computeIfAbsent(key, _ -> viewFactory.get());
        currentView = view;
        contentArea.getChildren().setAll(view);
        refreshCurrentView();
    }

    private void refreshCurrentView() {
        if (currentView instanceof RefreshableView refreshable) {
            refreshable.refresh();
        }
    }
}
