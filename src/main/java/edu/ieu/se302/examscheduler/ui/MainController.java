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
import javafx.beans.binding.ObjectBinding;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;

import java.io.IOException;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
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
    private Task<?> active;
    private boolean canAdjust;
    private ImportedData data;
    private ExamPeriod period;
    private Availability availability = new Availability();
    private Schedule validatedSchedule;
    private List<Schedule> alternatives = List.of();

    // The binding observes the committed field without owning a second schedule.
    private final ObjectBinding<Schedule> published = new ObjectBinding<>() {
        @Override protected Schedule computeValue() {
            return validatedSchedule;
        }
    };

    /** Connects the desktop workflow to the shared application services. */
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

    @FXML private StackPane tables;
    @FXML private VBox resultPanel;
    @FXML private Label metrics;
    @FXML private MenuItem settings;
    @FXML private MenuItem compare;
    @FXML private Hyperlink optionLink;
    @FXML private MenuItem importItem;
    @FXML private MenuItem openItem;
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
            Node content;
            try {
                FXMLLoader loader = viewLoader(tab);
                content = loader.load();
                loader.<TimetableView>getController().observe(published, () -> data);
            } catch (IOException | RuntimeException ex) {
                Label problem = new Label(text("dialog.error", tab.getText(), errorDetail(ex)));
                problem.getStyleClass().add("error");
                problem.setWrapText(true);
                content = problem;
            }
            tables.getChildren().add(content);
            content.visibleProperty().bind(tab.selectedProperty());
            content.managedProperty().bind(content.visibleProperty());
            String menuLabel = tab.getUserData().equals("DayView") ? "By Day and Time Slot" : "By " + tab.getText();
            RadioMenuItem item = new RadioMenuItem(menuLabel);
            item.setToggleGroup(group);
            item.disableProperty().bind(tab.disableProperty());
            item.setOnAction(event -> {
                views.getSelectionModel().select(tab);
                item.setSelected(true);
            });
            views.getSelectionModel().selectedItemProperty().addListener(
                    (observable, old, selected) -> item.setSelected(selected == tab));
            item.setSelected(views.getSelectionModel().getSelectedItem() == tab);
            viewMenu.getItems().add(item);
        }
        invalidateResults();
    }

    private FXMLLoader viewLoader(Tab tab) {
        return new FXMLLoader(getClass().getResource("/ui/view/" + tab.getUserData() + ".fxml"));
    }

    @FXML
    private void openHelp() {
        showDialog("HelpView", "AESS Help — Offline", (HelpController controller) -> {});
    }

    private boolean hasLocations() {
        return data != null && !data.classrooms().isEmpty() && data.classrooms().stream().allMatch(
                room -> room.getBuildingBlock() != null && !room.getBuildingBlock().isBlank());
    }

    private void updateOptionLabel() {
        optionLink.setText(options.isSameBlockAndFloor()
                ? "Scheduling options  ·  Same block and floor" : "Scheduling options");
    }

    @FXML
    private void openOptions() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Optional Scheduling Settings");
        dialog.initOwner(status.getScene().getWindow());
        CheckBox location = new CheckBox("Use the same building block and floor for a split exam");
        location.setId("sameLocation");
        location.setDisable(!hasLocations());
        location.setSelected(options.isSameBlockAndFloor());
        Label explanation = new Label(hasLocations()
                ? "Changing this setting clears the current timetable."
                : "Requires building and floor information for every classroom, for example C203.");
        explanation.setWrapText(true);
        explanation.getStyleClass().add("muted");
        Label goal = new Label("Optimization goal");
        goal.getStyleClass().add("section");
        Label unavailable = new Label("Optimization goals are unavailable in this build. "
                + "You can generate and validate without a goal.");
        unavailable.setWrapText(true);
        VBox panel = new VBox(14, location, explanation, new Separator(), goal, unavailable);
        panel.setPrefWidth(490);
        panel.getStyleClass().add("dialog-body");
        dialog.getDialogPane().getStylesheets().addAll(status.getScene().getStylesheets());
        dialog.getDialogPane().setContent(panel);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.APPLY);
        dialog.getDialogPane().lookupButton(ButtonType.APPLY).getStyleClass().add("primary");
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.APPLY
                && location.isSelected() != options.isSameBlockAndFloor()) {
            options.setSameBlockAndFloor(location.isSelected());
            updateOptionLabel();
            invalidateResults();
            status.setText("Scheduling options updated. Generate a new timetable.");
        }
    }

    Path chooseSource() {
        return TimetableFile.JSON.chooseSource(status.getScene().getWindow());
    }

    private record Loaded(Schedule schedule, String warning) {}

    @FXML
    private void openTimetable() {
        if (active != null || worker.isShutdown() || data == null) return;
        Path source;
        try {
            source = chooseSource();
        } catch (RuntimeException ex) {
            status.setText(text("chooser.error", errorDetail(ex)));
            return;
        }
        if (source == null) return;
        SchedulingInputs accepted = inputs();
        Task<Loaded> task = new Task<>() {
            @Override protected Loaded call() {
                Schedule loaded = repository.loadSchedule(source);
                SchedulingInputs.prepareLoaded(loaded);
                if (isCancelled()) return null;
                SchedulingInputs snapshot = accepted.copy();
                if (snapshot.period() == null) {
                    snapshot = new SchedulingInputs(snapshot.data(), loaded.getExamPeriod(), snapshot.options());
                }
                try {
                    snapshot.validate(loaded, checker);
                    return new Loaded(loaded, null);
                } catch (IllegalStateException invalid) {
                    return new Loaded(loaded, errorDetail(invalid));
                }
            }
        };
        // Opening must not consume an existing recovery proposal or replace a good result on failure.
        String previousTitle = outcome.getText();
        String previousDetail = nextStep.getText();
        Runnable restore = () -> {
            outcome.setText(previousTitle);
            nextStep.setText(previousDetail);
        };
        track(task, loaded -> {
            restore.run();
            if (loaded.warning() != null) {
                status.setText(text("load.validate.error", loaded.warning()));
                preview(loaded);
                return;
            }
            if (period == null) {
                ExamPeriod saved = loaded.schedule().getExamPeriod();
                Alert prompt = new Alert(Alert.AlertType.CONFIRMATION,
                        text("range", DATE.format(saved.getStartDate()),
                                DATE.format(saved.getStartDate().plusDays(saved.getNumberOfDays() - 1)))
                                + "  ·  " + saved.getAllAvailableSlots().size() + " available slots",
                        ButtonType.CANCEL, ButtonType.APPLY);
                prompt.initOwner(status.getScene().getWindow());
                prompt.getDialogPane().getStylesheets().addAll(status.getScene().getStylesheets());
                prompt.setHeaderText("Use the exam period from this timetable?");
                if (prompt.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.APPLY) {
                    status.setText(text("load.cancelled"));
                    return;
                }
                applyPeriod(saved);
            }
            alternatives = List.of();
            publish(loaded.schedule());
            status.setText(text("loaded", loaded.schedule().getExams().size()));
        }, () -> {
            restore.run();
            status.setText(text("load.cancelled"));
        }, failure -> {
            restore.run();
            String detail = text("load.error", source.getFileName(), errorDetail(failure));
            status.setText(detail);
            Alert alert = new Alert(Alert.AlertType.ERROR, detail, ButtonType.OK);
            alert.initOwner(status.getScene().getWindow());
            alert.getDialogPane().getStylesheets().addAll(status.getScene().getStylesheets());
            alert.setHeaderText(text("open.error.header"));
            alert.showAndWait();
        });
        refreshCommands();
        feedback(text("loading"), text("loading.detail"));
        worker.execute(task);
    }

    /** The preview has its own controls and no publication, comparison or output actions. */
    private void preview(Loaded loaded) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(status.getScene().getWindow());
        dialog.setTitle(text("preview"));
        DialogPane pane = dialog.getDialogPane();
        pane.getStylesheets().addAll(status.getScene().getStylesheets());
        pane.getButtonTypes().add(ButtonType.CLOSE);
        Label warning = new Label(text("load.validate.error", loaded.warning()));
        warning.setId("invalidWarning");
        warning.getStyleClass().add("error");
        warning.setWrapText(true);
        TabPane preview = new TabPane();
        preview.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        for (Tab tab : views.getTabs()) {
            FXMLLoader loader = viewLoader(tab);
            try {
                Parent content = loader.load();
                content.lookupAll(".verified").forEach(badge -> {
                    badge.setManaged(false);
                    badge.setVisible(false);
                });
                loader.<TimetableView>getController().refresh(loaded.schedule(), null);
                preview.getTabs().add(new Tab(tab.getText(), content));
            } catch (IOException | RuntimeException ex) {
                status.setText(text("dialog.error", text("preview"), errorDetail(ex)));
                return;
            }
        }
        VBox body = new VBox(12, warning, preview);
        VBox.setVgrow(preview, javafx.scene.layout.Priority.ALWAYS);
        body.setPrefSize(940, 500);
        pane.setContent(body);
        dialog.setResizable(true);
        dialog.showAndWait();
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
            dialog.setMinWidth(Math.min(910, root.prefWidth(-1)));
            dialog.setMinHeight(view.equals("PeriodSettings") || view.equals("Comparison") ? 620 : 490);
            dialog.showAndWait();
        } catch (IOException | LinkageError ex) {
            status.setText(text("dialog.error", title, ex.getMessage()));
        }
    }

    @FXML
    private void exit() {
        status.getScene().getWindow().hide();
    }

    void importFiles(ImportRequest request) throws FileFormatException {
        ImportedData previous = data;
        ImportedData candidate;
        try {
            var owner = status.getScene() == null ? null : status.getScene().getWindow();
            candidate = FxWork.run(owner, "Reading input files…",
                    () -> importer.importFiles(request, previous));
        } catch (java.util.concurrent.CompletionException failure) {
            if (failure.getCause() instanceof FileFormatException format) throw format;
            throw failure;
        }
        // The current parser can return an empty list for a blank enrollment file.
        if (candidate.courses().isEmpty()) {
            throw new FileFormatException(candidate.enrollmentFile().getFileName().toString(), 0,
                    text("no.courses"));
        }
        data = candidate;
        if (!hasLocations()) options.setSameBlockAndFloor(false);
        updateOptionLabel();
        invalidateResults();
        importButton.setText(text("replace"));
        importButton.getStyleClass().remove("primary");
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

    Availability availabilityDraft() {
        return availability.copy();
    }

    void acceptPeriod(ExamPeriod candidate, Availability draft, boolean retry) {
        if (retry && (!canAdjust || active != null)) return;
        candidate.setRestrictions(draft.restrictions());
        availability = draft;
        updatePeriod(candidate);
        if (retry) generateTimetable();
    }

    void applyPeriod(ExamPeriod candidate) {
        acceptPeriod(candidate, Availability.from(candidate), false);
    }

    private void updatePeriod(ExamPeriod candidate) {
        if (SchedulingInputs.samePeriod(period, candidate)) {
            status.setText(text("unchanged"));
            return;
        }
        period = new ExamPeriod(candidate);
        invalidateResults();
        dates.setText(text("range", DATE.format(period.getStartDate()),
                DATE.format(period.getStartDate().plusDays(period.getNumberOfDays() - 1))));
        String summary = text("slots", period.getNumberOfDays(), period.getAllAvailableSlots().size());
        int blocked = period.getUnavailableSlots().size();
        slots.setText(blocked == 0 ? summary : summary + "   ·   Unavailable  " + blocked);
        status.setText(text("applied"));
    }

    private SchedulingInputs inputs() {
        return new SchedulingInputs(data, period, options);
    }

    private void invalidateResults() {
        stopActiveTask();
        validatedSchedule = null;
        published.invalidate();
        metrics.setText("");
        alternatives = List.of();
        views.getSelectionModel().clearSelection();
        clearAdjustments();
        outcome.setText(text("empty"));
        nextStep.setText(text(data == null ? (period == null ? "start" : "need.data")
                : period == null ? "need.period" : "ready"));
        refreshCommands();
    }

    private void refreshCommands() {
        boolean busy = active != null;
        settings.setDisable(busy || data == null);
        compare.setDisable(busy || validatedSchedule == null);
        views.setDisable(busy || validatedSchedule == null);
        tables.setVisible(!views.isDisable());
        resultPanel.setVisible(busy || canAdjust || validatedSchedule == null);
        openItem.setDisable(busy || data == null);
        importItem.setDisable(busy);
        periodItem.setDisable(busy);
        generate.setDisable(busy || !inputs().usable());
        adjust.setDisable(busy || !canAdjust);
        save.setDisable(busy || validatedSchedule == null);
        export.setDisable(save.isDisable());
        calendar.setVisible(!busy && !canAdjust);
        progress.setVisible(busy);
        cancelSearch.setVisible(busy);
        adjustments.setVisible(!adjust.isDisable());
    }

    @FXML
    private void generateTimetable() {
        if (active != null || worker.isShutdown() || !inputs().usable()) return;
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
        runTask(task, "running", "running.detail", this::present);
    }

    private <T> void runTask(Task<T> task, String title, String detail, Consumer<T> success) {
        track(task, success, () -> feedback(text("cancelled"), text("try.again")), cause -> {
            if (cause instanceof UnsupportedOperationException) {
                feedback(text("unavailable"), text("backend", errorDetail(cause)));
            } else {
                feedback(text("failed"), errorDetail(cause));
            }
        });
        clearAdjustments();
        refreshCommands();
        feedback(text(title), text(detail));
        worker.execute(task);
    }

    private <T> void track(Task<T> task, Consumer<T> success, Runnable cancelled, Consumer<Throwable> failed) {
        task.setOnSucceeded(event -> {
            if (finish(task)) success.accept(task.getValue());
        });
        task.setOnCancelled(event -> {
            if (finish(task)) cancelled.run();
        });
        task.setOnFailed(event -> {
            if (finish(task)) failed.accept(task.getException());
        });
        active = task;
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

    private void present(SchedulingResult result) {
        if (result.status == SchedulingResult.Status.SUCCESS) {
            alternatives = List.of();
            publish(result.candidate);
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
            details.append(text("unscheduled", codes)).append("\n\n");
        }
        if (result.reasons != null) {
            // The engine includes a headline before the feasibility/search details.
            int first = result.feasibility != null && !result.reasons.isEmpty() ? 1 : 0;
            details.append(String.join("\n", result.reasons.subList(first, result.reasons.size())));
        }
        canAdjust = true;
        resultPanel.getStyleClass().add("recovery");
        try {
            for (RelaxationOption option : policy.suggest(result, new ExamPeriod(period), data)) {
                RelaxationOption reviewed = option.type == RelaxationOption.Type.ADD_SLOT
                        && option.date != null && !availability.allows(option.date, option.startTime)
                        ? policy.suggestSlot(new ExamPeriod(period), availability::allows) : option;
                if (reviewed == null) continue;
                String label = switch (reviewed.type) {
                    case ADD_DAY -> text("more.days", reviewed.count);
                    case ADD_SLOT -> text("more.slots", DATE.format(reviewed.date), reviewed.startTime);
                };
                Button button = new Button(label);
                button.setTooltip(new Tooltip(reviewed.description));
                button.setOnAction(event -> reviewSuggestion(reviewed));
                adjustments.getChildren().add(button);
            }
        } catch (RuntimeException ex) {
            details.append("\n").append(text("suggest.error", errorDetail(ex)));
        }
        feedback(title, details.toString().strip());
        refreshCommands();
    }

    private void publish(Schedule schedule) {
        clearAdjustments();
        validatedSchedule = schedule;
        published.invalidate();
        int exams = schedule.getExams().size();
        long days = schedule.getExams().stream().map(exam -> exam.getTimeSlot().getDate()).distinct().count();
        int seats = schedule.getExams().stream().mapToInt(Exam::getTotalAssignedSeats).sum();
        metrics.setText("Exams  %d     ·     Exam days  %d     ·     Assigned seats  %d".formatted(exams, days, seats));
        outcome.setText(text("validated"));
        nextStep.setText(text("summary", exams, days, seats));
        status.setText(text("validated"));
        refreshCommands();
        if (views.getSelectionModel().isEmpty()) views.getSelectionModel().selectFirst();
    }

    private record Comparison(List<Schedule> valid, boolean exhaustive, int rejected) {}

    @FXML
    private void compareAlternatives() {
        if (active != null || worker.isShutdown() || validatedSchedule == null) return;
        SchedulingInputs accepted = inputs();
        Task<Comparison> search = new Task<>() {
            @Override protected Comparison call() {
                SchedulingInputs copy = accepted.copy();
                AlternativeSearchResult result = engine.generateAlternatives(copy.data(), copy.period(),
                        copy.options(), 10, this::isCancelled);
                if (isCancelled()) return null;
                if (result == null || result.alternatives == null) throw new IllegalStateException(text("no.response"));
                List<Schedule> valid = new ArrayList<>();
                int rejected = 0;
                for (Schedule schedule : result.alternatives) {
                    if (isCancelled()) return null;
                    try {
                        accepted.validate(schedule, checker);
                        valid.add(schedule);
                    } catch (IllegalStateException invalid) {
                        rejected++;
                    }
                }
                return new Comparison(List.copyOf(valid), result.exhaustive, rejected);
            }
        };
        runTask(search, "comparing", "compare.detail", result -> {
            alternatives = result.valid();
            status.setText(text("validated"));
            showDialog("Comparison", "Compare Alternatives", (ComparisonController controller) ->
                    controller.configure(validatedSchedule, alternatives, result.exhaustive(),
                            result.rejected(), engine, this::selectAlternative));
        });
    }

    private void selectAlternative(Schedule selected) {
        if (active != null || !alternatives.contains(selected)) return;
        try {
            inputs().validate(selected, checker);
        } catch (RuntimeException ex) {
            status.setText(text("retained", errorDetail(ex)));
            return;
        }
        publish(selected);
        status.setText("Validated alternative selected. All views updated.");
    }

    private void clearAdjustments() {
        canAdjust = false;
        resultPanel.getStyleClass().remove("recovery");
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
        } catch (RuntimeException ex) {
            status.setText(text("suggest.error", errorDetail(ex)));
        }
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
        SchedulingInputs snapshot = inputs();
        try {
            RuntimeException invalid = FxWork.run(status.getScene().getWindow(), "Validating and writing timetable…", () -> {
                try {
                    snapshot.validate(current, checker);
                } catch (RuntimeException failure) {
                    return failure;
                }
                if (format == TimetableFile.CSV) repository.exportToCsv(current, destination);
                else repository.saveSchedule(current, destination);
                return null;
            });
            if (invalid != null) {
                invalidateResults();
                feedback(text("rejected"), errorDetail(invalid));
                return;
            }
            status.setText(text("written", destination));
        } catch (RuntimeException ex) {
            status.setText(text("write.error", destination, errorDetail(ex)));
        }
    }
}
