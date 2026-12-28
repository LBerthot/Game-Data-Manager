package com.gamedata.ui.components;

import com.gamedata.config.SpringContext;
import com.gamedata.domain.entity.DataVersion;
import com.gamedata.service.DataVersionService;
import com.gamedata.service.VersionContextService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;

/**
 * Context indicator: the version currently being browsed and its editability,
 * nothing else — every lifecycle action lives in the Versions view. The padlock
 * sums up the state: closed when read-only (click to activate the version for
 * editing, with a confirmation since it is not the latest of its package), open
 * when editable — clickable to deactivate an activated version, disabled on the
 * latest version which is naturally always editable.
 */
public class ContextBar extends HBox {

    private static final String LOCKED = "🔒";
    private static final String UNLOCKED = "🔓";

    private final VersionContextService versionContext;
    private final DataVersionService dataVersionService;
    private final Runnable onContextChanged;

    private final Label versionLabel = new Label();
    private final Button lockButton = new Button();

    public ContextBar(Runnable onContextChanged) {
        this.versionContext = SpringContext.getBean(VersionContextService.class);
        this.dataVersionService = SpringContext.getBean(DataVersionService.class);
        this.onContextChanged = onContextChanged;

        setSpacing(8);
        setAlignment(Pos.CENTER_LEFT);
        setPadding(new Insets(6, 15, 6, 15));
        getStyleClass().add("context-bar");

        versionLabel.getStyleClass().add("context-version-label");
        lockButton.getStyleClass().addAll("button", "button-flat");
        lockButton.setOnAction(_ -> handleLockToggle());

        var contextLabel = new Label("Context:");
        contextLabel.getStyleClass().add("label-subtitle");
        getChildren().addAll(contextLabel, versionLabel, lockButton);
        refresh();
    }

    /** Rebuilds the indicator state from the persisted context. */
    public final void refresh() {
        var active = versionContext.getActiveVersion();
        versionLabel.setText(active.getDataPackage().getName().concat(" • ").concat(active.getVersionCode()));

        boolean editable = versionContext.isEditable(active);
        lockButton.setText(editable ? UNLOCKED : LOCKED);
        lockButton.setDisable(editable && !active.isActivated());
        if (!editable) {
            lockButton.setTooltip(new Tooltip("Read-only — click to unlock this version for editing"));
        } else if (active.isActivated()) {
            lockButton.setTooltip(new Tooltip("Editable (activated) — click to lock it back"));
        } else {
            lockButton.setTooltip(new Tooltip("Editable — latest version of its package"));
        }
    }

    private void handleLockToggle() {
        var active = versionContext.getActiveVersion();
        if (active.isActivated()) {
            dataVersionService.setActivated(active.getId(), false);
        } else {
            var confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Unlock version");
            confirm.setHeaderText("Unlock ".concat(active.getVersionCode()).concat(" for editing?"));
            confirm.setContentText("This is not the latest version of its package. "
                    .concat("Unlocking it makes it editable — remember to lock it back when done."));
            if (confirm.showAndWait().filter(btn -> btn == ButtonType.OK).isEmpty()) {
                return;
            }
            dataVersionService.setActivated(active.getId(), true);
        }
        onContextChanged.run();
    }
}
