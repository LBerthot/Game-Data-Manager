package com.gamedata.ui.components;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.service.DataVersionService;
import com.gamedata.service.VersionContextService;
import com.gamedata.ui.dialogs.NewVersionDialog;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.util.StringConverter;
import lombok.extern.slf4j.Slf4j;

/**
 * Version context toolbar: active version selector (package • code), editability
 * badge, activation toggle for older versions, version creation and deletion.
 * Every mutation is followed by the {@code onContextChanged} callback so the
 * main view refreshes everything.
 */
@Slf4j
public class ContextBar extends HBox {

    private final VersionContextService versionContext;
    private final DataVersionService dataVersionService;
    private final Runnable onContextChanged;

    private final ComboBox<DataVersion> versionCombo = new ComboBox<>();
    private final Label editabilityBadge = new Label();
    private final Button activationToggle = new Button();
    private boolean updating;

    public ContextBar(Runnable onContextChanged) {
        this.versionContext = SpringContext.getBean(VersionContextService.class);
        this.dataVersionService = SpringContext.getBean(DataVersionService.class);
        this.onContextChanged = onContextChanged;

        setSpacing(10);
        setAlignment(Pos.CENTER_LEFT);
        setPadding(new Insets(6, 15, 6, 15));
        getStyleClass().add("context-bar");

        versionCombo.setPrefWidth(220);
        versionCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(DataVersion version) {
                return version == null ? ""
                        : version.getDataPackage().getName().concat(" • ").concat(version.getVersionCode());
            }

            @Override
            public DataVersion fromString(String string) {
                return null;
            }
        });
        versionCombo.setOnAction(_ -> handleSwitch());

        activationToggle.setOnAction(_ -> handleActivationToggle());

        Button newVersionButton = new Button("+ Version");
        newVersionButton.getStyleClass().addAll("button", "button-primary");
        newVersionButton.setOnAction(_ -> handleNewVersion());

        Button deleteVersionButton = new Button("Delete");
        deleteVersionButton.getStyleClass().addAll("button", "button-danger");
        deleteVersionButton.setOnAction(_ -> handleDelete());

        getChildren().addAll(new Label("Context:"), versionCombo, editabilityBadge, activationToggle, newVersionButton, deleteVersionButton);
        refresh();
    }

    /** Rebuilds the selector state from the persisted context without re-triggering a switch. */
    public final void refresh() {
        updating = true;
        try {
            var active = versionContext.getActiveVersion();
            var versions = dataVersionService.findAllWithPackage();
            versionCombo.getItems().setAll(versions);
            versions.stream().filter(v -> v.getId().equals(active.getId())).findFirst().ifPresent(versionCombo::setValue);
            refreshEditabilityState(active);
        } finally {
            updating = false;
        }
    }

    private void refreshEditabilityState(DataVersion active) {
        boolean editable = versionContext.isEditable(active);
        editabilityBadge.setText(editable ? "editable" : "read-only");
        editabilityBadge.getStyleClass().setAll("badge", editable ? "badge-success" : "badge-warning");

        boolean showToggle = active.isActivated() || !editable;
        activationToggle.setVisible(showToggle);
        activationToggle.setManaged(showToggle);
        activationToggle.setText(active.isActivated() ? "Deactivate" : "Activate");
    }

    private void handleSwitch() {
        if (updating) {
            return;
        }
        var selected = versionCombo.getValue();
        if (selected == null || selected.getId().equals(versionContext.getActiveVersionId())) {
            return;
        }
        versionContext.switchTo(selected.getId());
        onContextChanged.run();
    }

    private void handleActivationToggle() {
        var active = versionContext.getActiveVersion();
        if (active.isActivated()) {
            dataVersionService.setActivated(active.getId(), false);
        } else {
            var confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Activate version");
            confirm.setHeaderText("Activate ".concat(active.getVersionCode()).concat(" for editing?"));
            confirm.setContentText("This is not the latest version of its package. "
                    .concat("Activating it makes it editable — remember to deactivate when done."));
            if (confirm.showAndWait().filter(btn -> btn == ButtonType.OK).isEmpty()) {
                return;
            }
            dataVersionService.setActivated(active.getId(), true);
        }
        onContextChanged.run();
    }

    private void handleNewVersion() {
        var active = versionContext.getActiveVersion();
        var packageVersions = dataVersionService.findByPackageId(active.getDataPackage().getId());
        var latest = packageVersions.getLast();
        var dialog = new NewVersionDialog(dataVersionService, packageVersions.reversed(), latest);
        dialog.showAndWait().ifPresent(input -> {
            try {
                var created = dataVersionService.create(input.parentVersionId(), input.versionCode(), input.description());
                versionContext.switchTo(created.getId());
                onContextChanged.run();
            } catch (Exception ex) {
                log.error("Version creation failed", ex);
                showError("Version creation failed", ex.getMessage());
            }
        });
    }

    private void handleDelete() {
        var active = versionContext.getActiveVersion();
        boolean lastOfPackage;
        try {
            lastOfPackage = dataVersionService.isLastOfPackage(active.getId());
        } catch (Exception ex) {
            showError("Delete failed", ex.getMessage());
            return;
        }

        var confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete version");
        confirm.setHeaderText("Delete ".concat(active.getDataPackage().getName())
                .concat(" • ").concat(active.getVersionCode()).concat("?"));
        confirm.setContentText(lastOfPackage
                ? "This is the last version of package ".concat(active.getDataPackage().getCode())
                    .concat(" — the package itself will be deleted. All data will be lost.")
                : "Every row of this version will be permanently deleted. The context will switch to its parent version.");

        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(_ -> {
                    try {
                        dataVersionService.delete(active.getId());
                        onContextChanged.run();
                    } catch (Exception ex) {
                        log.error("Version deletion failed", ex);
                        showError("Cannot delete version", ex.getMessage());
                    }
                });
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
