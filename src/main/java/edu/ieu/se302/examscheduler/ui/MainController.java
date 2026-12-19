package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Exam;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.persistence.ClassroomFileParser;
import edu.ieu.se302.examscheduler.persistence.EnrollmentFileParser;
import edu.ieu.se302.examscheduler.persistence.FileFormatException;
import edu.ieu.se302.examscheduler.persistence.ReferenceListParser;
import edu.ieu.se302.examscheduler.persistence.ScheduleRepository;
import edu.ieu.se302.examscheduler.service.*;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;

import java.io.IOException;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** The main window is the sole owner of committed input and result state. */
public class MainController {
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, dd MMM uuuu", Locale.ENGLISH);
    private static final ResourceBundle TEXT = ResourceBundle.getBundle("ui.labels");

    private final DataImporter importer = new DataImporter(
            new ClassroomFileParser(), new EnrollmentFileParser(), new ReferenceListParser());
    private final SchedulingOptions options = new SchedulingOptions();
    private final SchedulerEngine engine;
    private final RelaxationPolicy policy;
    private final ConstraintChecker checker;
    private final ScheduleRepository repository;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("aess-scheduler").factory());
    private Task<SchedulingResult> active;
    private boolean canAdjust;
    private ImportedData data;
    private ExamPeriod period;
    private Schedule validatedSchedule;
    private List<Schedule> alternatives = List.of();

    public MainController() {
        this(new ConstraintChecker());
    }

    private MainController(ConstraintChecker checker) {
        this(new SchedulerEngine(new ConflictGraphBuilder(), new RoomAssigner(), checker),
                new RelaxationPolicy(), checker, new ScheduleRepository());
    }

    MainController(SchedulerEngine engine, RelaxationPolicy policy,
                   ConstraintChecker checker, ScheduleRepository repository) {
        this.engine = engine;
        this.policy = policy;
        this.checker = checker;
        this.repository = repository;
    }

    @FXML private MenuItem importItem;
    @FXML private MenuItem periodItem;
    @FXML private Button importButton;
    @FXML private Menu viewMenu;
    @FXML private TabPane views;
    @FXML private Label dataSummary;
    @FXML private Label references;
    @FXML private Label dates;
    @FXML private Label slots;
    @FXML private MenuItem generate;
    @FXML private MenuItem adjust;
    @FXML private MenuItem save;
    @FXML private MenuItem export;
    @FXML private Node calendar;
    @FXML private ProgressIndicator progress;
    @FXML private Button cancelSearch;
    @FXML private FlowPane adjustments;
    @FXML private Label outcome;
    @FXML private Label nextStep;
    @FXML private Label status;
    @FXML private StackPane viewHost;
    @FXML private VBox resultOverlay;
    @FXML private Label invalidWarning;
    @FXML private MenuItem openItem;

    private ClassroomViewController classroomCtrl;
    private StudentViewController studentCtrl;
    private CourseViewController courseCtrl;
    private DayViewController dayCtrl;

    static String text(String key, Object... args) {
        return TEXT.getString(key).formatted(args);
    }

    @FXML
    private void initialize() {
        status.sceneProperty().flatMap(Scene::windowProperty).addListener((obs, old, window) -> {
            if (window != null) {
                window.addEventHandler(WindowEvent.WINDOW_HIDDEN, event -> shutdown());
            }
        });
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
        loadViews();
        invalidateResults();
    }

    @FXML
    private void openImport() {
        showDialog("ImportDialog", text(data == null ? "import" : "replace"),
                (ImportController controller) -> controller.configure(this, data));
    }

    @FXML
    private void openPeriod() {
        editPeriod(period, false);
    }

    private void editPeriod(ExamPeriod draft, boolean retry) {
        showDialog("PeriodSettings", text(retry ? "adjust" : "period"),
                (PeriodSettingsController controller) -> {
                    controller.configure(this, draft);
                    if (retry) controller.retryAfterApply();
                });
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
    private void openHelp() {
        showDialog("HelpView", "Help", (HelpController controller) -> {});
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
        if (SchedulingInputs.samePeriod(period, candidate)) {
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

    private SchedulingInputs inputs() {
        return new SchedulingInputs(data, period, options);
    }

    private void invalidateResults() {
        stopActiveTask();
        validatedSchedule = null;
        alternatives = List.of();
        views.getSelectionModel().clearSelection();
        views.setDisable(true);
        viewHost.setVisible(false);
        viewHost.setManaged(false);
        invalidWarning.setVisible(false);
        invalidWarning.setManaged(false);
        resultOverlay.setVisible(true);
        resultOverlay.setManaged(true);
        clearAdjustments();
        outcome.setText(text("empty"));
        nextStep.setText(text(data == null ? (period == null ? "start" : "need.data")
                : period == null ? "need.period" : "ready"));
        refreshCommands();
    }

    private void refreshCommands() {
        boolean busy = active != null;
        importItem.setDisable(busy);
        periodItem.setDisable(busy);
        generate.setDisable(busy || !inputs().usable());
        adjust.setDisable(busy || !canAdjust);
        save.setDisable(busy || validatedSchedule == null);
        export.setDisable(save.isDisable());
        openItem.setDisable(busy || data == null);
        calendar.setVisible(!busy && !canAdjust && !viewHost.isVisible());
        progress.setVisible(busy);
        cancelSearch.setVisible(busy);
        adjustments.setVisible(!adjust.isDisable());
    }

    @FXML
    private void generateTimetable() {
        if (active != null || worker.isShutdown() || !inputs().usable()) return;
        viewHost.setVisible(false);
        viewHost.setManaged(false);
        invalidWarning.setVisible(false);
        invalidWarning.setManaged(false);
        resultOverlay.setVisible(true);
        resultOverlay.setManaged(true);
        SchedulingInputs accepted = inputs();
        Task<SchedulingResult> task = new Task<>() {
            @Override
            protected SchedulingResult call() {
                SchedulingInputs snapshot = accepted.copy();
                SchedulingResult result = engine.generate(snapshot.data(), snapshot.period(),
                        snapshot.options(), this::isCancelled);
                if (isCancelled()) return null;
                if (result == null || result.status == null) throw new IllegalStateException(text("no.response"));
                if (result.status == SchedulingResult.Status.SUCCESS) {
                    if (result.failureKind != null || (result.unscheduledCourses != null
                            && !result.unscheduledCourses.isEmpty())) {
                        throw new IllegalStateException(text("incomplete"));
                    }
                    accepted.validate(result.candidate, checker);
                }
                return result;
            }
        };
        task.setOnSucceeded(event -> {
            if (finish(task)) present(task.getValue());
        });
        task.setOnCancelled(event -> {
            if (finish(task)) feedback(text("cancelled"), text("try.again"));
        });
        task.setOnFailed(event -> {
            if (!finish(task)) return;
            Throwable cause = task.getException();
            if (cause instanceof UnsupportedOperationException) {
                feedback(text("unavailable"), text("backend"));
            } else {
                feedback(text("failed"), errorDetail(cause));
            }
        });
        active = task;
        clearAdjustments();
        refreshCommands();
        feedback(text("running"), text("running.detail"));
        worker.execute(task);
    }

    // Completions may already be queued on the FX thread when inputs change or the window closes.
    private boolean finish(Task<?> task) {
        if (task != active) return false;
        active = null;
        refreshCommands();
        return true;
    }

    @FXML
    private void cancelGeneration() {
        if (active != null) active.cancel();
    }

    private void stopActiveTask() {
        Task<?> previous = active;
        active = null;
        if (previous != null) previous.cancel();
    }

    private void shutdown() {
        stopActiveTask();
        worker.shutdownNow();
    }

    private void loadViews() {
        String[] viewNames = {"ClassroomView", "StudentView", "CourseView", "DayView"};
        for (String name : viewNames) {
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/ui/view/" + name + ".fxml"));
                Node node = loader.load();
                viewHost.getChildren().add(node);
                switch (name) {
                    case "ClassroomView" -> classroomCtrl = loader.getController();
                    case "StudentView"   -> studentCtrl   = loader.getController();
                    case "CourseView"    -> courseCtrl    = loader.getController();
                    case "DayView"       -> dayCtrl       = loader.getController();
                }
            } catch (IOException ex) {
                viewHost.getChildren().add(new javafx.scene.control.Label(name + " unavailable"));
            }
        }
        views.getSelectionModel().selectedIndexProperty().addListener(
                (obs, old, idx) -> switchView(idx.intValue()));
    }

    private void switchView(int index) {
        var children = viewHost.getChildren();
        int show = index < 0 ? 0 : index;
        for (int i = 0; i < children.size(); i++) {
            boolean visible = i == show;
            children.get(i).setVisible(visible);
            children.get(i).setManaged(visible);
        }
    }

    private void configureViews(Schedule schedule) {
        if (classroomCtrl != null) classroomCtrl.configure(schedule);
        if (studentCtrl   != null) studentCtrl.configure(schedule);
        if (courseCtrl    != null) courseCtrl.configure(schedule);
        if (dayCtrl       != null) dayCtrl.configure(schedule);
        invalidWarning.setVisible(false);
        invalidWarning.setManaged(false);
        views.setDisable(false);
        int idx = views.getSelectionModel().getSelectedIndex();
        if (idx < 0) {
            views.getSelectionModel().selectFirst();
            idx = 0;
        }
        switchView(idx);
        viewHost.setVisible(true);
        viewHost.setManaged(true);
        resultOverlay.setVisible(false);
        resultOverlay.setManaged(false);
    }

    @FXML
    private void openTimetable() {
        if (active != null || data == null) return;
        Path source;
        try {
            source = TimetableFile.JSON.chooseSource(status.getScene().getWindow());
        } catch (RuntimeException ex) {
            status.setText(text("chooser.error", errorDetail(ex)));
            return;
        }
        if (source == null) return;
        Schedule loaded;
        try {
            loaded = repository.loadSchedule(source);
        } catch (RuntimeException ex) {
            showAlert(text("open.error.header"), text("load.error", source.getFileName(), errorDetail(ex)));
            return;
        }
        // Always show the views so the user can inspect the data.
        validatedSchedule = null;
        configureViews(loaded);
        if (!checker.validate(loaded, data, options)) {
            ValidationReport report = checker.check(loaded, data, options);
            String warning = "This timetable is not valid: " + report.summary();
            invalidWarning.setText(warning);
            invalidWarning.setVisible(true);
            invalidWarning.setManaged(true);
            refreshCommands();
            status.setText(text("load.validate.error", report.summary()));
            return;
        }
        // Valid: enable save/export.
        validatedSchedule = loaded;
        refreshCommands();
        status.setText(text("loaded", loaded.getExams().size()));
    }

    private void showAlert(String header, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.initOwner(status.getScene().getWindow());
        alert.setHeaderText(header);
        alert.showAndWait();
    }

    private void present(SchedulingResult result) {
        if (result.status == SchedulingResult.Status.SUCCESS) {
            alternatives = List.of();
            int exams = result.candidate.getExams().size();
            long days = result.candidate.getExams().stream()
                    .map(exam -> exam.getTimeSlot().getDate()).distinct().count();
            int seats = result.candidate.getExams().stream()
                    .mapToInt(Exam::getTotalAssignedSeats).sum();
            validatedSchedule = result.candidate;
            outcome.setText(text("validated"));
            nextStep.setText(text("summary", exams, days, seats));
            status.setText(text("validated"));
            configureViews(validatedSchedule);
            refreshCommands();
            return;
        }
        if (result.failureKind == null) {
            feedback(text("failed"), text("no.response"));
            return;
        }
        String title = switch (result.failureKind) {
            case PROVEN_INFEASIBLE -> text("infeasible");
            case SEARCH_COMPLETED_NO_RESULT -> text("exhausted");
            case SEARCH_LIMIT_REACHED -> text("limit");
            case CANCELLED -> text("cancelled");
        };
        if (result.failureKind == SchedulingResult.FailureKind.CANCELLED) {
            feedback(title, text("try.again"));
            return;
        }
        StringBuilder details = new StringBuilder();
        if (result.unscheduledCourses != null && !result.unscheduledCourses.isEmpty()) {
            String codes = result.unscheduledCourses.stream().map(course -> course.getCourseCode())
                    .collect(Collectors.joining(", "));
            details.append(text("unscheduled", codes)).append("\n");
        }
        if (result.reasons != null) details.append(String.join("\n", result.reasons));
        canAdjust = true;
        try {
            for (RelaxationOption option : policy.suggest(result, new ExamPeriod(period), data)) {
                String label = switch (option.type) {
                    case ADD_DAY -> text("more.days", option.count);
                    case ADD_SLOT -> text("more.slots", DATE.format(option.date), option.startTime);
                };
                Button button = new Button(label);
                button.setTooltip(new Tooltip(option.description));
                button.setOnAction(event -> reviewSuggestion(option));
                adjustments.getChildren().add(button);
            }
        } catch (UnsupportedOperationException ex) {
            details.append("\n").append(text("no.policy"));
        } catch (RuntimeException ex) {
            details.append("\n").append(text("suggest.error", errorDetail(ex)));
        }
        feedback(title, details.toString().strip());
        refreshCommands();
    }

    private void clearAdjustments() {
        canAdjust = false;
        // The first control is the permanent manual edit action.
        adjustments.getChildren().remove(1, adjustments.getChildren().size());
    }

    private void feedback(String title, String detail) {
        outcome.setText(title);
        nextStep.setText(detail);
        status.setText(validatedSchedule == null ? title : text("retained", title));
    }

    private String errorDetail(Throwable cause) {
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    @FXML
    private void adjustPeriod() {
        if (canAdjust && active == null) editPeriod(new ExamPeriod(period), true);
    }

    private void reviewSuggestion(RelaxationOption option) {
        if (!canAdjust || active != null) return;
        ExamPeriod draft = new ExamPeriod(period);
        try {
            policy.apply(draft, option);
            editPeriod(draft, true);
        } catch (UnsupportedOperationException ex) {
            status.setText(text("no.policy"));
        } catch (RuntimeException ex) {
            status.setText(text("suggest.error", errorDetail(ex)));
        }
    }

    void applyAndRetry(ExamPeriod candidate) {
        if (!canAdjust || active != null) return;
        applyPeriod(candidate);
        generateTimetable();
    }

    @FXML
    private void saveTimetable() {
        write(TimetableFile.JSON);
    }

    @FXML
    private void exportCsv() {
        write(TimetableFile.CSV);
    }

    Path chooseDestination(TimetableFile format) {
        return format.choose(status.getScene().getWindow());
    }

    private void write(TimetableFile format) {
        if (active != null || validatedSchedule == null) return;
        Schedule current = validatedSchedule;
        Path destination;
        try {
            destination = chooseDestination(format);
        } catch (RuntimeException ex) {
            status.setText(text("chooser.error", errorDetail(ex)));
            return;
        }
        if (destination == null || validatedSchedule != current || active != null) return;
        try {
            inputs().validate(current, checker);
            if (format == TimetableFile.CSV) current = inputs().forCsv(current, checker);
        } catch (RuntimeException ex) {
            invalidateResults();
            feedback(text("rejected"), errorDetail(ex));
            return;
        }
        try {
            if (format == TimetableFile.CSV) repository.exportToCsv(current, destination);
            else repository.saveSchedule(current, destination);
            status.setText(text("written", destination));
        } catch (RuntimeException ex) {
            status.setText(text("write.error", destination, errorDetail(ex)));
        }
    }
}
