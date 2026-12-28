package com.gamedata;

import com.gamedata.config.SpringContext;
import com.gamedata.ui.MainView;
import com.gamedata.ui.ThemeManager;
import javafx.application.Application;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class GameDataManagerApp extends Application {

    private static final String APP_TITLE = "Game Data Manager";

    @Override
    public void init() {
        log.info("Initializing Spring context...");
        SpringContext.initialize();
    }

    @Override
    public void start(Stage primaryStage) {
        log.info("Starting Game Data Manager application...");

        try {
            // Get screen dimensions - 75% width, 75% height
            Rectangle2D screenBounds = Screen.getPrimary().getVisualBounds();
            double width = screenBounds.getWidth() * 0.75;
            double height = screenBounds.getHeight() * 0.75;

            // Center the window on screen
            double x = screenBounds.getMinX() + (screenBounds.getWidth() - width) / 2;
            double y = screenBounds.getMinY() + (screenBounds.getHeight() - height) / 2;

            var mainView = new MainView();
            var scene = new Scene(mainView, width, height);

            ThemeManager.getInstance().setScene(scene);

            primaryStage.setTitle(APP_TITLE);
            primaryStage.setScene(scene);
            primaryStage.setX(x);
            primaryStage.setY(y);
            primaryStage.setMinWidth(800);
            primaryStage.setMinHeight(700);
            primaryStage.setMaximized(true);

            primaryStage.show();
            log.info("Application started successfully at {}x{} (centered)", (int) width, (int) height);

        } catch (Exception e) {
            log.error("Failed to start application", e);
            throw new IllegalStateException("Application startup failed", e);
        }
    }

    @Override
    public void stop() {
        log.info("Shutting down application...");
        SpringContext.close();
        log.info("Application shutdown complete");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
