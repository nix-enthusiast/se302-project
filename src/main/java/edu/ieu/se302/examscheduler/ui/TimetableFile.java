package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.util.AppPaths;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static edu.ieu.se302.examscheduler.ui.MainController.text;

enum TimetableFile {
    JSON("json"), CSV("csv");

    private final String extension;

    TimetableFile(String extension) {
        this.extension = extension;
    }

    Path choose(Window owner) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(text("save." + extension));
        chooser.setInitialFileName("exam_timetable." + extension);
        File documents = AppPaths.defaultDocuments().toFile();
        if (documents.isDirectory()) chooser.setInitialDirectory(documents);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                text(extension + ".filter"), "*." + extension));
        File file = chooser.showSaveDialog(owner);
        if (file == null) return null;
        Path target = withExtension(file.toPath());
        // Windows already confirms replacement for the exact path it returns.
        // An extension added here can select a different, existing file.
        if (!target.equals(file.toPath()) && Files.exists(target)) {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    text("overwrite.detail", target), ButtonType.YES, ButtonType.CANCEL);
            confirm.initOwner(owner);
            confirm.setHeaderText(text("overwrite"));
            if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.YES) return null;
        }
        return target;
    }

    Path chooseSource(Window owner) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(text("open.json"));
        File documents = AppPaths.defaultDocuments().toFile();
        if (documents.isDirectory()) chooser.setInitialDirectory(documents);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                text(extension + ".filter"), "*." + extension));
        File file = chooser.showOpenDialog(owner);
        return file == null ? null : file.toPath();
    }

    Path withExtension(Path path) {
        String name = path.getFileName().toString();
        return name.toLowerCase(Locale.ROOT).endsWith("." + extension)
                ? path : path.resolveSibling(name + "." + extension);
    }
}
