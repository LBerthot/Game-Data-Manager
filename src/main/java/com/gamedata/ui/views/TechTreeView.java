package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.dto.ResearchDTO;
import com.gamedata.domain.dto.SkillDTO;
import com.gamedata.service.ResearchService;
import com.gamedata.service.SkillService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

import java.util.*;
import java.util.stream.Collectors;

public class TechTreeView extends VBox implements RefreshableView {

    private final ResearchService researchService;
    private final SkillService skillService;
    private final ScrollPane scrollPane;
    private final Pane treePane;
    private ComboBox<Integer> tierFilter;
    private ComboBox<String> skillFilter;
    private ComboBox<String> colorModeCombo;
    private final Map<Long, SkillDTO> skillMap = new HashMap<>();
    
    private double dragStartX;
    private double dragStartY;
    private double translateStartX;
    private double translateStartY;

    private static final double NODE_WIDTH = 150;
    private static final double NODE_HEIGHT = 60;
    private static final double H_SPACING = 80;
    private static final double V_SPACING = 120;

    private static final String[] TIER_COLORS = {"#95a5a6", "#27ae60", "#3498db", "#9b59b6", "#e67e22", "#e74c3c"};
    
    private static final String COLOR_BY_TIER = "Color by Tier";
    private static final String COLOR_BY_SKILL = "Color by Skill";

    public TechTreeView() {
        this.researchService = SpringContext.getBean(ResearchService.class);
        this.skillService = SpringContext.getBean(SkillService.class);

        setPadding(new Insets(20));
        setSpacing(15);

        Label title = new Label("Technology Tree");
        title.getStyleClass().add("content-header");

        HBox toolbar = createToolbar();

        treePane = new Pane();
        treePane.setMinSize(800, 600);

        scrollPane = new ScrollPane(treePane);
        scrollPane.setFitToWidth(true);
        scrollPane.setPannable(false);
        VBox.setVgrow(scrollPane, Priority.ALWAYS);
        
        setupPanAndZoom();

        getChildren().addAll(title, toolbar, scrollPane);
    }
    
    private void setupPanAndZoom() {
        treePane.setOnMousePressed(this::handleMousePressed);
        treePane.setOnMouseDragged(this::handleMouseDragged);
        
        scrollPane.addEventFilter(ScrollEvent.SCROLL, event -> {
            if (event.isControlDown()) {
                double zoomFactor = event.getDeltaY() > 0 ? 1.1 : 0.9;
                double newScaleX = treePane.getScaleX() * zoomFactor;
                double newScaleY = treePane.getScaleY() * zoomFactor;
                
                if (newScaleX >= 0.3 && newScaleX <= 3.0) {
                    treePane.setScaleX(newScaleX);
                    treePane.setScaleY(newScaleY);
                }
                event.consume();
            }
        });
    }
    
    private void handleMousePressed(MouseEvent event) {
        dragStartX = event.getSceneX();
        dragStartY = event.getSceneY();
        translateStartX = treePane.getTranslateX();
        translateStartY = treePane.getTranslateY();
    }
    
    private void handleMouseDragged(MouseEvent event) {
        double deltaX = event.getSceneX() - dragStartX;
        double deltaY = event.getSceneY() - dragStartY;
        treePane.setTranslateX(translateStartX + deltaX);
        treePane.setTranslateY(translateStartY + deltaY);
    }

    private HBox createToolbar() {
        HBox toolbar = new HBox(10);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        tierFilter = new ComboBox<>();
        tierFilter.getItems().add(null);
        for (int i = 1; i <= 6; i++) {
            tierFilter.getItems().add(i);
        }
        tierFilter.setPromptText("All Tiers");
        tierFilter.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Integer tier) {
                return tier == null ? "All Tiers" : "Tier ".concat(tier.toString());
            }

            @Override
            public Integer fromString(String s) {
                return null;
            }
        });
        tierFilter.setOnAction(_ -> refresh());

        skillFilter = new ComboBox<>();
        skillFilter.getItems().add("All Skills");
        skillService.findAll().stream()
                .map(SkillDTO::name)
                .sorted()
                .forEach(skillFilter.getItems()::add);
        skillFilter.setValue("All Skills");
        skillFilter.setOnAction(_ -> refresh());
        
        colorModeCombo = new ComboBox<>();
        colorModeCombo.getItems().addAll(COLOR_BY_TIER, COLOR_BY_SKILL);
        colorModeCombo.setValue(COLOR_BY_TIER);
        colorModeCombo.setOnAction(_ -> refresh());

        Button refreshBtn = new Button("Refresh");
        refreshBtn.getStyleClass().add("button");
        refreshBtn.setOnAction(_ -> refresh());

        Button zoomInBtn = new Button("+");
        zoomInBtn.setOnAction(_ -> {
            treePane.setScaleX(treePane.getScaleX() * 1.1);
            treePane.setScaleY(treePane.getScaleY() * 1.1);
        });

        Button zoomOutBtn = new Button("-");
        zoomOutBtn.setOnAction(_ -> {
            treePane.setScaleX(treePane.getScaleX() * 0.9);
            treePane.setScaleY(treePane.getScaleY() * 0.9);
        });

        Button resetBtn = new Button("Reset View");
        resetBtn.setOnAction(_ -> {
            treePane.setScaleX(1.0);
            treePane.setScaleY(1.0);
            treePane.setTranslateX(0);
            treePane.setTranslateY(0);
        });

        Label zoomLabel = new Label("Zoom:");
        toolbar.getChildren().addAll(
                new Label("Tier:"), tierFilter,
                new Label("Skill:"), skillFilter,
                new Label("Colors:"), colorModeCombo,
                new Region() {{ HBox.setHgrow(this, Priority.ALWAYS); }},
                zoomLabel, zoomOutBtn, zoomInBtn, resetBtn,
                refreshBtn
        );

        return toolbar;
    }

    @Override
    public void refresh() {
        treePane.getChildren().clear();
        
        // Load skills for color mapping
        skillMap.clear();
        for (SkillDTO skill : skillService.findAll()) {
            skillMap.put(skill.id(), skill);
        }

        List<ResearchDTO> researches = researchService.findAll();
        Integer selectedTier = tierFilter.getValue();
        String selectedSkill = skillFilter.getValue();

        if (selectedTier != null) {
            researches = researches.stream()
                    .filter(r -> r.tier().equals(selectedTier))
                    .collect(Collectors.toList());
        }
        if (selectedSkill != null && !"All Skills".equals(selectedSkill)) {
            researches = researches.stream()
                    .filter(r -> selectedSkill.equals(r.skillName()))
                    .collect(Collectors.toList());
        }

        if (researches.isEmpty()) {
            Label emptyLabel = new Label("No researches to display.\nDrag to pan, Ctrl+Scroll to zoom.");
            emptyLabel.getStyleClass().add("empty-state-text");
            emptyLabel.setLayoutX(300);
            emptyLabel.setLayoutY(200);
            treePane.getChildren().add(emptyLabel);
            return;
        }

        Map<Long, ResearchDTO> researchMap = researches.stream()
                .collect(Collectors.toMap(ResearchDTO::id, r -> r));

        // Calculate depth for each research (hierarchy level based on prerequisites)
        Map<Long, Integer> depths = calculateDepths(researches, researchMap);
        
        // Group by calculated depth
        Map<Integer, List<ResearchDTO>> byDepth = researches.stream()
                .collect(Collectors.groupingBy(r -> depths.getOrDefault(r.id(), 0)));

        Map<Long, double[]> positions = new HashMap<>();

        int maxDepth = byDepth.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
        
        double yOffset = 50;
        for (int depth = 0; depth <= maxDepth; depth++) {
            List<ResearchDTO> depthResearches = byDepth.getOrDefault(depth, List.of());
            if (depthResearches.isEmpty()) continue;
            
            // Sort by tier within same depth for consistency
            depthResearches.sort(Comparator.comparingInt(ResearchDTO::tier).thenComparing(ResearchDTO::name));

            double xOffset = 50;
            for (ResearchDTO research : depthResearches) {
                positions.put(research.id(), new double[]{xOffset, yOffset});
                xOffset += NODE_WIDTH + H_SPACING;
            }
            yOffset += NODE_HEIGHT + V_SPACING;
        }

        // Draw connection lines
        for (ResearchDTO research : researches) {
            double[] pos = positions.get(research.id());
            if (pos == null) continue;

            for (Long prereqId : research.prerequisiteIds()) {
                double[] prereqPos = positions.get(prereqId);
                if (prereqPos != null) {
                    Line line = new Line(
                            prereqPos[0] + NODE_WIDTH / 2,
                            prereqPos[1] + NODE_HEIGHT,
                            pos[0] + NODE_WIDTH / 2,
                            pos[1]
                    );
                    line.setStroke(Color.web("#888888"));
                    line.setStrokeWidth(2);
                    line.getStrokeDashArray().addAll(5.0, 5.0);
                    treePane.getChildren().add(line);
                }
            }
        }

        // Draw nodes
        for (ResearchDTO research : researches) {
            double[] pos = positions.get(research.id());
            if (pos == null) continue;

            StackPane node = createResearchNode(research);
            node.setLayoutX(pos[0]);
            node.setLayoutY(pos[1]);
            treePane.getChildren().add(node);
        }

        double maxX = positions.values().stream().mapToDouble(p -> p[0]).max().orElse(800) + NODE_WIDTH + 100;
        double maxY = positions.values().stream().mapToDouble(p -> p[1]).max().orElse(600) + NODE_HEIGHT + 100;
        treePane.setMinSize(maxX, maxY);
        
        // Add help text
        Label helpLabel = new Label("Drag to pan • Ctrl+Scroll to zoom");
        helpLabel.setStyle("-fx-text-fill: #666; -fx-font-size: 10px;");
        helpLabel.setLayoutX(10);
        helpLabel.setLayoutY(maxY - 30);
        treePane.getChildren().add(helpLabel);
    }
    
    private Map<Long, Integer> calculateDepths(List<ResearchDTO> researches, Map<Long, ResearchDTO> researchMap) {
        Map<Long, Integer> depths = new HashMap<>();
        
        for (ResearchDTO research : researches) {
            calculateDepth(research, researchMap, depths, new HashSet<>());
        }
        
        return depths;
    }
    
    private int calculateDepth(ResearchDTO research, Map<Long, ResearchDTO> researchMap, 
                               Map<Long, Integer> depths, Set<Long> visited) {
        if (depths.containsKey(research.id())) {
            return depths.get(research.id());
        }
        
        if (visited.contains(research.id())) {
            return 0; // Cycle detected
        }
        visited.add(research.id());
        
        int maxPrereqDepth = -1;
        for (Long prereqId : research.prerequisiteIds()) {
            ResearchDTO prereq = researchMap.get(prereqId);
            if (prereq != null) {
                int prereqDepth = calculateDepth(prereq, researchMap, depths, visited);
                maxPrereqDepth = Math.max(maxPrereqDepth, prereqDepth);
            }
        }
        
        int depth = maxPrereqDepth + 1;
        depths.put(research.id(), depth);
        return depth;
    }

    private StackPane createResearchNode(ResearchDTO research) {
        StackPane node = new StackPane();

        VBox content = new VBox(2);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(8, 12, 8, 12));

        Text nameText = new Text(research.name());
        nameText.setFill(Color.WHITE);
        nameText.setStyle("-fx-font-weight: bold; -fx-font-size: 11px;");
        nameText.setTextAlignment(TextAlignment.CENTER);

        Text tierText = new Text("Tier ".concat(research.tier().toString()));
        tierText.setFill(Color.web("#ffffffcc"));
        tierText.setStyle("-fx-font-size: 10px;");

        content.getChildren().addAll(nameText, tierText);
        
        // Calculate width based on text
        double textWidth = Math.max(nameText.getLayoutBounds().getWidth(), 80);
        double nodeWidth = Math.max(textWidth + 30, NODE_WIDTH);
        
        Rectangle rect = new Rectangle(nodeWidth, NODE_HEIGHT);
        rect.setFill(Color.web(getNodeColor(research)));
        rect.setArcWidth(10);
        rect.setArcHeight(10);
        rect.setStroke(Color.web("#ffffff33"));
        rect.setStrokeWidth(2);

        node.getChildren().addAll(rect, content);
        node.setPrefSize(nodeWidth, NODE_HEIGHT);

        Tooltip tooltip = new Tooltip(
                research.name().concat("\n").concat("Tier: ").concat(research.tier().toString())
                        .concat("\n").concat("Prerequisites: ").concat(String.valueOf(research.prerequisiteIds().size()))
                        .concat("\n").concat("Unlocks: ").concat(String.valueOf(research.unlockedItemCount())).concat(" items")
        );
        Tooltip.install(node, tooltip);

        node.setOnMouseEntered(_ -> {
            rect.setStroke(Color.WHITE);
            rect.setStrokeWidth(3);
        });
        node.setOnMouseExited(_ -> {
            rect.setStroke(Color.web("#ffffff33"));
            rect.setStrokeWidth(2);
        });

        return node;
    }

    private String getNodeColor(ResearchDTO research) {
        if (COLOR_BY_SKILL.equals(colorModeCombo.getValue()) && research.skillId() != null) {
            SkillDTO skill = skillMap.get(research.skillId());
            if (skill != null && skill.color() != null) {
                return skill.color();
            }
        }
        return TIER_COLORS[Math.min(research.tier() - 1, 5)];
    }
}
