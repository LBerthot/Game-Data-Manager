package com.gamedata.ui.components;

import com.gamedata.config.SpringContext;
import com.gamedata.service.ExportImportService;
import javafx.scene.control.Alert;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import lombok.extern.slf4j.Slf4j;

import java.io.File;

@Slf4j
public class ExportImportBar extends MenuBar {
    public static final String EXPORT_FAILED = "Export failed";
    private final ExportImportService exportImportService;
    private final Runnable onDataChanged;

    public ExportImportBar(Runnable onDataChanged) {
        this.exportImportService = SpringContext.getBean(ExportImportService.class);
        this.onDataChanged = onDataChanged;

        Menu fileMenu = new Menu("File");

        MenuItem exportJson = new MenuItem("Export to JSON...");
        exportJson.setOnAction(_ -> handleExportJson());

        MenuItem importJson = new MenuItem("Import from JSON...");
        importJson.setOnAction(_ -> handleImportJson());

        MenuItem exportCsv = new MenuItem("Export to CSV...");
        exportCsv.setOnAction(_ -> handleExportCsv());

        fileMenu.getItems().addAll(exportJson, importJson, exportCsv);
        getMenus().add(fileMenu);
    }

    private void handleExportJson() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Export to JSON");
        fileChooser.setInitialFileName("gamedata_export.json");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON Files", "*.json"));

        File file = fileChooser.showSaveDialog(getScene().getWindow());
        if (file != null) {
            try {
                exportImportService.exportToJson(file.toPath());
                showSuccess("Export successful", "Data exported to ".concat(file.getName()));
            } catch (Exception ex) {
                log.error(EXPORT_FAILED, ex);
                showError(EXPORT_FAILED, ex.getMessage());
            }
        }
    }

    private void handleImportJson() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Import from JSON");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON Files", "*.json"));

        File file = fileChooser.showOpenDialog(getScene().getWindow());
        if (file != null) {
            try {
                exportImportService.importFromJson(file.toPath());
                showSuccess("Import successful", "Data imported from ".concat(file.getName()));
                onDataChanged.run();
            } catch (Exception ex) {
                log.error("Import failed", ex);
                showError("Import failed", ex.getMessage());
            }
        }
    }

    private void handleExportCsv() {
        DirectoryChooser dirChooser = new DirectoryChooser();
        dirChooser.setTitle("Select Export Directory");

        File dir = dirChooser.showDialog(getScene().getWindow());
        if (dir != null) {
            try {
                exportImportService.exportToCsv(dir.toPath());
                showSuccess("Export successful", "CSV files exported to ".concat(dir.getName()));
            } catch (Exception ex) {
                log.error("CSV export failed", ex);
                showError(EXPORT_FAILED, ex.getMessage());
            }
        }
    }

    private void showSuccess(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText("An error occurred");
        alert.setContentText(message);
        alert.showAndWait();
    }
}
