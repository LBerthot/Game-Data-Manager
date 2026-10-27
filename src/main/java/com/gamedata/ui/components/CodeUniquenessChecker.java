package com.gamedata.ui.components;

import javafx.animation.PauseTransition;
import javafx.scene.control.Label;
import javafx.util.Duration;
import lombok.Getter;

import java.util.function.BiPredicate;

/**
 * Debounced "code already exists" check for dialogs. Each {@link #check(String)}
 * call resets a short pause; the underlying uniqueness query runs once the user
 * stops typing, replacing the previous thread-per-keystroke approach.
 *
 * The query runs on the JavaFX thread — the indexed H2 lookup is sub-millisecond
 * and running it there keeps the result race-free by construction.
 */
public final class CodeUniquenessChecker {

    private static final Duration DEBOUNCE_DELAY = Duration.millis(300);
    private static final String TAKEN_MESSAGE = "Code already exists!";

    private final BiPredicate<String, Long> existsChecker;
    private final Long excludeId;
    private final Label errorLabel;
    private final Runnable onStateChange;
    private final PauseTransition debounce;

    private String pendingCode = "";
    @Getter
    private boolean taken;

    /**
     * @param existsChecker (code, excludeId) → true when the code is taken
     * @param excludeId     id of the entity being edited, or null on create
     * @param errorLabel    label that displays the "taken" message
     * @param onStateChange invoked after each result so the dialog can revalidate its save button
     */
    public CodeUniquenessChecker(BiPredicate<String, Long> existsChecker, Long excludeId, Label errorLabel, Runnable onStateChange) {
        this.existsChecker = existsChecker;
        this.excludeId = excludeId;
        this.errorLabel = errorLabel;
        this.onStateChange = onStateChange;
        this.debounce = new PauseTransition(DEBOUNCE_DELAY);
        this.debounce.setOnFinished(_ -> {
            taken = existsChecker.test(pendingCode, excludeId);
            errorLabel.setText(taken ? TAKEN_MESSAGE : "");
            onStateChange.run();
        });
    }

    /** Call from the code field's text listener. Empty input clears the state immediately. */
    public void check(String code) {
        pendingCode = code == null ? "" : code.trim();
        if (pendingCode.isEmpty()) {
            debounce.stop();
            taken = false;
            errorLabel.setText("");
            onStateChange.run();
            return;
        }
        debounce.playFromStart();
    }

}
