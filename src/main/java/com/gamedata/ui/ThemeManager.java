package com.gamedata.ui;

import javafx.scene.Scene;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.Properties;

@Slf4j
public class ThemeManager {
    private static final String PREFS_FILE = "user-preferences.properties";
    private static final String THEME_KEY = "theme";
    
    @Getter
    public enum Theme {
        LIGHT("Light", "/styles/theme-light.css"),
        DARK("Dark", "/styles/theme-dark.css");
        
        private final String displayName;
        private final String cssPath;
        
        Theme(String displayName, String cssPath) {
            this.displayName = displayName;
            this.cssPath = cssPath;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }
    
    private static ThemeManager instance;
    @Getter
    private Theme currentTheme;
    private Scene scene;
    
    private ThemeManager() {
        currentTheme = loadSavedTheme();
    }
    
    public static ThemeManager getInstance() {
        if (instance == null) {
            instance = new ThemeManager();
        }
        return instance;
    }
    
    public void setScene(Scene scene) {
        this.scene = scene;
        applyTheme(currentTheme);
    }

    public void setTheme(Theme theme) {
        this.currentTheme = theme;
        applyTheme(theme);
        saveTheme(theme);
    }
    
    private void applyTheme(Theme theme) {
        if (scene == null) return;
        
        scene.getStylesheets().clear();
        
        String baseCss = Objects.requireNonNull(getClass().getResource("/styles/base.css")).toExternalForm();
        String themeCss = Objects.requireNonNull(getClass().getResource(theme.getCssPath())).toExternalForm();
        
        scene.getStylesheets().addAll(baseCss, themeCss);
        log.info("Applied theme: {}", theme.getDisplayName());
    }
    
    private Theme loadSavedTheme() {
        try {
            Path prefsPath = getPreferencesPath();
            if (Files.exists(prefsPath)) {
                Properties props = new Properties();
                try (InputStream is = Files.newInputStream(prefsPath)) {
                    props.load(is);
                }
                String themeName = props.getProperty(THEME_KEY);
                if (themeName == null) {
                    return Theme.LIGHT;
                }
                return Theme.valueOf(themeName);
            }
        } catch (Exception e) {
            log.warn("Could not load saved theme, using default", e);
        }
        return Theme.LIGHT;
    }
    
    private void saveTheme(Theme theme) {
        try {
            Path prefsPath = getPreferencesPath();
            Files.createDirectories(prefsPath.getParent());
            Properties props = new Properties();
            
            if (Files.exists(prefsPath)) {
                try (InputStream is = Files.newInputStream(prefsPath)) {
                    props.load(is);
                }
            }
            
            props.setProperty(THEME_KEY, theme.name());
            
            try (OutputStream os = Files.newOutputStream(prefsPath)) {
                props.store(os, "Game Data Manager User Preferences");
            }
            log.info("Saved theme preference: {}", theme.name());
        } catch (Exception e) {
            log.error("Could not save theme preference", e);
        }
    }
    
    private Path getPreferencesPath() {
        return Paths.get(System.getProperty("user.home"), ".gamedata", PREFS_FILE);
    }
}
