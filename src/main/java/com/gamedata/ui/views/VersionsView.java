package com.gamedata.ui.views;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.entity.DataPackage;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.service.DataPackageService;
import com.gamedata.service.DataVersionService;
import com.gamedata.service.VersionContextService;
import com.gamedata.ui.dialogs.ManageDependenciesDialog;
import com.gamedata.ui.dialogs.NewPackageDialog;
import com.gamedata.ui.dialogs.NewVersionDialog;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import lombok.extern.slf4j.Slf4j;

/**
 * Management view of packages and their versions: a tree showing every package
 * with its versions and their states (latest, active, activated, editable),
 * plus the lifecycle actions — new package, new version, activation, dependency
 * management, deletion — and context switching by double-click.
 */
@Slf4j
public class VersionsView extends VBox implements RefreshableView {

    private final DataPackageService packageService;
    private final DataVersionService versionService;
    private final VersionContextService versionContext;
    private final Runnable onContextChanged;

    private final TreeView<Object> tree = new TreeView<>();
    private final java.util.Map<Long, String> stateLabels = new java.util.HashMap<>();
    private final Button switchButton = new Button("Switch to");
    private final Button newVersionButton = new Button("+ Version");
    private final Button activationButton = new Button();
    private final Button dependenciesButton = new Button("Dependencies");
    private final Button deleteButton = new Button("Delete");

    public VersionsView(Runnable onContextChanged) {
        this.packageService = SpringContext.getBean(DataPackageService.class);
        this.versionService = SpringContext.getBean(DataVersionService.class);
        this.versionContext = SpringContext.getBean(VersionContextService.class);
        this.onContextChanged = onContextChanged;

        setSpacing(10);
        setPadding(new Insets(15));

        var title = new Label("Packages & Versions");
        title.getStyleClass().add("view-title");

        var newPackageButton = new Button("+ New Package");
        newPackageButton.getStyleClass().addAll("button", "button-primary");
        newPackageButton.setOnAction(_ -> handleNewPackage());

        tree.setShowRoot(false);
        tree.setCellFactory(_ -> new VersionTreeCell());
        tree.getSelectionModel().selectedItemProperty().addListener((_, _, _) -> updateActionState());
        tree.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                handleSwitchTo();
            }
        });
        VBox.setVgrow(tree, Priority.ALWAYS);

        switchButton.setOnAction(_ -> handleSwitchTo());
        newVersionButton.setOnAction(_ -> handleNewVersion());
        activationButton.setOnAction(_ -> handleActivationToggle());
        dependenciesButton.setOnAction(_ -> handleDependencies());
        deleteButton.getStyleClass().add("button-danger");
        deleteButton.setOnAction(_ -> handleDelete());
        var actions = new HBox(8, switchButton, newVersionButton, activationButton, dependenciesButton, deleteButton);
        actions.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(title, newPackageButton, tree, actions);
        refresh();
    }

    @Override
    public void refresh() {
        var selected = selectedVersion();
        var rootItem = new TreeItem<>();
        stateLabels.clear();
        for (var pkg : packageService.findAll()) {
            var packageItem = new TreeItem<>((Object) pkg);
            var versions = versionService.findByPackageId(pkg.getId());
            for (var version : versions) {
                stateLabels.put(version.getId(), stateSuffix(version, versions.getLast()));
                packageItem.getChildren().add(new TreeItem<>((Object) version));
            }
            packageItem.setExpanded(true);
            rootItem.getChildren().add(packageItem);
        }
        tree.setRoot(rootItem);
        if (selected != null) {
            reselect(selected.getId());
        }
        updateActionState();
    }

    private void reselect(Long versionId) {
        for (var packageItem : tree.getRoot().getChildren()) {
            for (var versionItem : packageItem.getChildren()) {
                if (versionItem.getValue() instanceof DataVersion version && version.getId().equals(versionId)) {
                    tree.getSelectionModel().select(versionItem);
                    return;
                }
            }
        }
    }

    private DataVersion selectedVersion() {
        var item = tree.getSelectionModel().getSelectedItem();
        return item != null && item.getValue() instanceof DataVersion version ? version : null;
    }

    private void updateActionState() {
        var selected = selectedVersion();
        boolean hasSelection = selected != null;
        switchButton.setDisable(!hasSelection || selected.getId().equals(versionContext.getActiveVersionId()));
        newVersionButton.setDisable(!hasSelection);
        // Core is the base layer — it never depends on anything
        dependenciesButton.setDisable(!hasSelection || DataPackage.CORE_CODE.equals(selected.getDataPackage().getCode()));
        deleteButton.setDisable(!hasSelection);
        activationButton.setDisable(!hasSelection);
        if (hasSelection) {
            boolean editable = versionContext.isEditable(selected);
            activationButton.setVisible(!editable || selected.isActivated());
            activationButton.setText(selected.isActivated() ? "Deactivate" : "Activate");
        }
    }

    private void handleSwitchTo() {
        var selected = selectedVersion();
        if (selected == null || selected.getId().equals(versionContext.getActiveVersionId())) {
            return;
        }
        versionContext.switchTo(selected.getId());
        onContextChanged.run();
    }

    private void handleNewVersion() {
        var selected = selectedVersion();
        if (selected == null) {
            return;
        }
        var packageVersions = versionService.findByPackageId(selected.getDataPackage().getId());
        var dialog = new NewVersionDialog(versionService, packageVersions.reversed(), packageVersions.getLast());
        dialog.showAndWait().ifPresent(input -> {
            try {
                var created = versionService.create(input.parentVersionId(), input.versionCode(), input.description());
                versionContext.switchTo(created.getId());
                onContextChanged.run();
            } catch (Exception ex) {
                log.error("Version creation failed", ex);
                showError("Version creation failed", ex.getMessage());
            }
        });
    }

    private void handleActivationToggle() {
        var selected = selectedVersion();
        if (selected == null) {
            return;
        }
        try {
            if (!selected.isActivated() && !versionContext.isEditable(selected)) {
                var confirm = new Alert(Alert.AlertType.CONFIRMATION);
                confirm.setTitle("Activate version");
                confirm.setHeaderText("Activate ".concat(selected.getVersionCode()).concat(" for editing?"));
                confirm.setContentText("This is not the latest version of its package. "
                        .concat("Activating it makes it editable — remember to deactivate when done."));
                if (confirm.showAndWait().filter(btn -> btn == ButtonType.OK).isEmpty()) {
                    return;
                }
            }
            versionService.setActivated(selected.getId(), !selected.isActivated());
            onContextChanged.run();
        } catch (Exception ex) {
            log.error("Activation toggle failed", ex);
            showError("Activation failed", ex.getMessage());
        }
    }

    private void handleDependencies() {
        var selected = selectedVersion();
        if (selected == null) {
            return;
        }
        new ManageDependenciesDialog(versionService, selected).showAndWait();
        refresh();
    }

    private void handleDelete() {
        var selected = selectedVersion();
        if (selected == null) {
            return;
        }
        boolean lastOfPackage;
        try {
            lastOfPackage = versionService.isLastOfPackage(selected.getId());
        } catch (Exception ex) {
            showError("Delete failed", ex.getMessage());
            return;
        }
        var confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete version");
        confirm.setHeaderText("Delete ".concat(selected.getDataPackage().getName())
                .concat(" • ").concat(selected.getVersionCode()).concat("?"));
        confirm.setContentText(lastOfPackage
                ? "This is the last version of package ".concat(selected.getDataPackage().getCode())
                    .concat(" — the package itself will be deleted. All data will be lost.")
                : "Every row of this version will be permanently deleted.");
        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(_ -> {
                    try {
                        versionService.delete(selected.getId());
                        onContextChanged.run();
                    } catch (Exception ex) {
                        log.error("Version deletion failed", ex);
                        showError("Cannot delete version", ex.getMessage());
                    }
                });
    }

    private void handleNewPackage() {
        // Cancelling the conflict confirmation reopens the dialog prefilled —
        // only cancelling the package dialog itself aborts the creation.
        NewPackageDialog.Input input = null;
        while (true) {
            var result = new NewPackageDialog(packageService, versionService, input).showAndWait();
            if (result.isEmpty()) {
                return;
            }
            input = result.get();
            try {
                var conflicts = packageService.analyzeConflicts(input.coreVersionId(), input.depVersionIds());
                if (!conflicts.isEmpty() && !confirmConflicts(conflicts)) {
                    continue;
                }
                var outcome = packageService.create(input.code(), input.name(), input.type(), input.description(),
                        input.coreVersionId(), input.depVersionIds());
                versionContext.switchTo(outcome.initialVersion().getId());
                onContextChanged.run();
                return;
            } catch (Exception ex) {
                log.error("Package creation failed", ex);
                showError("Package creation failed", ex.getMessage());
                return;
            }
        }
    }

    /** Asks the user to confirm conflict resolution — first-declared dependencies win. */
    private boolean confirmConflicts(java.util.List<com.gamedata.service.VersionCopyService.CopyConflict> conflicts) {
        var lines = new StringBuilder();
        for (var conflict : conflicts) {
            lines.append("• ").append(conflict.entityType()).append(" ").append(conflict.code())
                    .append(" — kept from ").append(conflict.keptVersionLabel())
                    .append(", dropped from ").append(conflict.droppedVersionLabel()).append("\n");
        }
        // A plain Alert content Label truncates long text with an ellipsis —
        // the conflicts go in a read-only text area so nothing is hidden.
        var intro = new javafx.scene.control.Label("Some rows exist in several dependencies with different content.\n"
                .concat("The first-declared dependency wins:"));
        intro.setWrapText(true);
        var conflictArea = new javafx.scene.control.TextArea(lines.toString());
        conflictArea.setEditable(false);
        conflictArea.setPrefRowCount(Math.min(conflicts.size() + 1, 12));
        conflictArea.setPrefWidth(480);
        var content = new javafx.scene.layout.VBox(8, intro, conflictArea);
        content.setPadding(new Insets(10));

        var confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Dependency conflicts");
        confirm.setHeaderText(conflicts.size() == 1 ? "1 conflict to resolve" : conflicts.size() + " conflicts to resolve");
        confirm.getDialogPane().setContent(content);
        confirm.getDialogPane().setPrefWidth(540);
        return confirm.showAndWait().filter(btn -> btn == ButtonType.OK).isPresent();
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /** Package rows in bold with their type, version rows with their state badges. */
    private class VersionTreeCell extends TreeCell<Object> {
        @Override
        protected void updateItem(Object item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            if (item instanceof DataPackage pkg) {
                setText(pkg.getName().concat("  [").concat(pkg.getType().name()).concat("]"));
                setStyle("-fx-font-weight: bold;");
            } else if (item instanceof DataVersion version) {
                setText(version.getVersionCode().concat(stateLabels.getOrDefault(version.getId(), "")));
                setStyle("");
            }
        }
    }

    private String stateSuffix(DataVersion version, DataVersion latestOfPackage) {
        var states = new StringBuilder();
        if (latestOfPackage.getId().equals(version.getId())) {
            states.append("  • latest");
        }
        if (version.getId().equals(versionContext.getActiveVersionId())) {
            states.append("  • active");
        }
        if (version.isActivated()) {
            states.append("  • activated");
        }
        states.append(versionContext.isEditable(version) ? "  • editable" : "  • read-only");
        return states.toString();
    }
}
