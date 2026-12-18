package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.persistence.FileFormatException;
import edu.ieu.se302.examscheduler.service.ImportRequest;
import edu.ieu.se302.examscheduler.service.ImportedData;
import edu.ieu.se302.examscheduler.util.Messages;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;

import static edu.ieu.se302.examscheduler.ui.MainController.text;

public class ImportController {
    @FXML private GridPane requiredFiles;
    @FXML private GridPane optionalFiles;
    @FXML private Label heading;
    @FXML private Label note;
    @FXML private Label error;
    @FXML private Button submitButton;

    private MainController main;
    private boolean replacing;
    private File lastDirectory;
    private FileRow rooms;
    private FileRow enrollments;
    private FileRow students;
    private FileRow courses;

    void configure(MainController main, ImportedData current) {
        this.main = main;
        replacing = current != null;
        if (replacing) {
            heading.setText(text("replace"));
            note.setText(text("replace.note"));
            submitButton.setText(text("replace"));
        }
        rooms = new FileRow(requiredFiles, 0, "rooms", replacing ? current.classroomFile() : null);
        enrollments = new FileRow(requiredFiles, 1, "enrollments", replacing ? current.enrollmentFile() : null);
        students = new FileRow(optionalFiles, 0, "students", replacing ? current.studentListFile() : null);
        courses = new FileRow(optionalFiles, 1, "courses", replacing ? current.courseListFile() : null);
    }

    @FXML
    private void submit() {
        if (!replacing && (rooms.selection == null || enrollments.selection == null)) {
            reject(text("required"));
            return;
        }
        if (replacing && rooms.selection == null && enrollments.selection == null
                && students.selection == null && courses.selection == null) {
            reject(text("missing.replacement"));
            return;
        }

        try {
            main.importFiles(new ImportRequest(rooms.selection, enrollments.selection,
                    students.selection, courses.selection));
            cancel();
        } catch (FileFormatException ex) {
            String detail = ex.getMessage();
            if (ex.getLineNumber() == 0) {
                detail = detail.replace(", line 0:", ":");
            }
            reject(detail + " " + text("retry"));
        } catch (StringIndexOutOfBoundsException ex) {
            // A lone quote in a student list can escape the parser's checked error path.
            reject(enrollments.effective().getFileName() + " — " + text("invalid.input"));
        }
    }

    File chooseFile(FileChooser chooser) {
        return chooser.showOpenDialog(note.getScene().getWindow());
    }

    private void reject(String message) {
        error.setText(replacing ? message + " " + Messages.IMPORT_FAILED : message);
        error.requestFocus();
    }

    @FXML
    private void cancel() {
        note.getScene().getWindow().hide();
    }

    /** Only the new selection is sent. The old path is displayed for context. */
    private final class FileRow {
        private final Path previous;
        private final TextField display = new TextField();
        private final Button clear;
        private Path selection;

        FileRow(GridPane grid, int row, String key, Path previous) {
            this.previous = previous;
            String name = text(key);
            Label label = new Label(name);
            label.setMinWidth(180);
            label.setLabelFor(display);
            display.setId(key);
            display.setEditable(false);
            display.setFocusTraversable(false);
            display.setMinWidth(90);
            display.setMaxWidth(Double.MAX_VALUE);
            GridPane.setHgrow(display, Priority.ALWAYS);
            Button browse = new Button(text("browse"));
            browse.setAccessibleText(text("browse.label", name));
            browse.setOnAction(event -> browse(name));
            clear = new Button(text(previous == null ? "clear" : "reset"));
            clear.setAccessibleText(text("clear.label", name));
            clear.setOnAction(event -> select(null));
            grid.addRow(row, label, display, browse, clear);
            select(null);
        }

        Path effective() {
            return selection == null ? previous : selection;
        }

        void select(Path path) {
            selection = path;
            clear.setDisable(path == null);
            String value = previous == null ? text("unselected") : text("accepted", previous.getFileName());
            display.setText(path == null ? value : path.getFileName().toString());
            display.setTooltip(effective() == null ? null : new Tooltip(effective().toString()));
            error.setText("");
        }

        void browse(String name) {
            FileChooser chooser = new FileChooser();
            chooser.setTitle(text("choose", name));
            File directory = effective() == null ? lastDirectory : effective().toFile().getParentFile();
            if (directory != null && directory.isDirectory()) {
                chooser.setInitialDirectory(directory);
            }
            chooser.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter(text("formats"), "*.txt", "*.csv"),
                    new FileChooser.ExtensionFilter(text("all.files"), "*.*"));
            File file = chooseFile(chooser);
            if (file != null) {
                lastDirectory = file.getParentFile();
                select(file.toPath());
            }
        }
    }
}
