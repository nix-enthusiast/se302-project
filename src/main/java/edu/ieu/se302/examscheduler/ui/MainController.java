package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.persistence.ClassroomFileParser;
import edu.ieu.se302.examscheduler.persistence.EnrollmentFileParser;
import edu.ieu.se302.examscheduler.persistence.FileFormatException;
import edu.ieu.se302.examscheduler.persistence.ReferenceListParser;
import edu.ieu.se302.examscheduler.service.DataImporter;
import edu.ieu.se302.examscheduler.service.ImportRequest;
import edu.ieu.se302.examscheduler.service.ImportedData;
import edu.ieu.se302.examscheduler.service.SchedulingOptions;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.Consumer;

/** The main window is the sole owner of committed input and result state. */
public class MainController {
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, dd MMM uuuu", Locale.ENGLISH);
    private static final ResourceBundle TEXT = ResourceBundle.getBundle("ui.labels");

    private final DataImporter importer = new DataImporter(
            new ClassroomFileParser(), new EnrollmentFileParser(), new ReferenceListParser());
    private final SchedulingOptions options = new SchedulingOptions();
    private final BooleanProperty generating = new SimpleBooleanProperty();
    private ImportedData data;
    private ExamPeriod period;
    private Schedule validatedSchedule;
    private List<Schedule> alternatives = List.of();

    @FXML private MenuItem importItem;
    @FXML private MenuItem periodItem;
    @FXML private Button importButton;
    @FXML private Menu viewMenu;
    @FXML private TabPane views;
    @FXML private Label dataSummary;
    @FXML private Label references;
    @FXML private Label dates;
    @FXML private Label slots;
    @FXML private Label nextStep;
    @FXML private Label status;

    static String text(String key, Object... args) {
        return TEXT.getString(key).formatted(args);
    }

    @FXML
    private void initialize() {
        importItem.disableProperty().bind(generating);
        periodItem.disableProperty().bind(generating);
        ToggleGroup group = new ToggleGroup();
        for (Tab tab : views.getTabs()) {
            tab.disableProperty().bind(views.disableProperty());
            RadioMenuItem item = new RadioMenuItem(tab.getText());
            item.setToggleGroup(group);
            item.disableProperty().bind(tab.disableProperty());
            item.setOnAction(event -> views.getSelectionModel().select(tab));
            tab.selectedProperty().addListener((observable, old, selected) -> item.setSelected(selected));
            viewMenu.getItems().add(item);
        }
        invalidateResults();
    }

    @FXML
    private void openImport() {
        showDialog("ImportDialog", text(data == null ? "import" : "replace"),
                (ImportController controller) -> controller.configure(this, data));
    }

    @FXML
    private void openPeriod() {
        showDialog("PeriodSettings", text("period"),
                (PeriodSettingsController controller) -> controller.configure(this, period));
    }

    private <T> void showDialog(String view, String title, Consumer<T> configure) {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/ui/view/" + view + ".fxml"));
        try {
            Parent root = loader.load();
            Stage dialog = new Stage();
            dialog.initOwner(status.getScene().getWindow());
            dialog.initModality(Modality.WINDOW_MODAL);
            dialog.setTitle(title);
            Scene scene = new Scene(root);
            scene.getStylesheets().addAll(status.getScene().getStylesheets());
            dialog.setScene(scene);
            configure.accept(loader.getController());
            dialog.setMinWidth(710);
            dialog.setMinHeight(490);
            dialog.showAndWait();
        } catch (IOException ex) {
            status.setText(text("dialog.error", title, ex.getMessage()));
        }
    }

    @FXML
    private void exit() {
        status.getScene().getWindow().hide();
    }

    void importFiles(ImportRequest request) throws FileFormatException {
        ImportedData candidate = importer.importFiles(request, data);
        // The current parser can return an empty list for a blank enrollment file.
        if (candidate.courses().isEmpty()) {
            throw new FileFormatException(candidate.enrollmentFile().getFileName().toString(), 0,
                    text("no.courses"));
        }
        data = candidate;
        invalidateResults();
        importButton.setText(text("replace"));
        dataSummary.setText(text("counts", data.classrooms().size(), data.courses().size(),
                data.students().size(), data.totalEnrollments()));
        references.setText(text("references",
                reference(data.studentListFile(), data.validStudentIds().size()),
                reference(data.courseListFile(), data.validCourseCodes().size())));
        status.setText(text("imported", data.totalCapacity()));
    }

    private String reference(Path file, int count) {
        return file == null ? text("omitted") : text("checked", count);
    }

    void applyPeriod(ExamPeriod candidate) {
        if (PeriodSettingsController.samePeriod(period, candidate)) {
            status.setText(text("unchanged"));
            return;
        }
        period = new ExamPeriod(candidate);
        invalidateResults();
        dates.setText(text("range", DATE.format(period.getStartDate()),
                DATE.format(period.getStartDate().plusDays(period.getNumberOfDays() - 1))));
        slots.setText(text("slots", period.getNumberOfDays(), period.getAllAvailableSlots().size()));
        status.setText(text("applied"));
    }

    private void invalidateResults() {
        validatedSchedule = null;
        alternatives = List.of();
        views.getSelectionModel().clearSelection();
        views.setDisable(true);
        if (data != null || period != null) {
            nextStep.setText(text(data == null ? "need.data" : period == null ? "need.period" : "ready"));
        }
    }
}
