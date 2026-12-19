package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.*;
import edu.ieu.se302.examscheduler.persistence.FileFormatException;
import edu.ieu.se302.examscheduler.persistence.ScheduleRepository;
import edu.ieu.se302.examscheduler.service.*;
import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.web.WebView;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

class ViewsWorkflowTest {
    private static final LocalDate DATE = LocalDate.of(2026, 12, 7);
    @TempDir Path temp;
    private Stage stage;
    private Path source;
    private ScheduleRepository repository = new ScheduleRepository();
    private Path destination;
    private Throwable fxFailure;
    private Thread.UncaughtExceptionHandler previousHandler;

    @BeforeEach
    void monitorFxErrors() throws Exception {
        fx(() -> {
            previousHandler = Thread.currentThread().getUncaughtExceptionHandler();
            Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> fxFailure = error);
            return null;
        });
    }
    private MainController main;
    private FXMLLoader loader;
    private ImportRequest files;
    private final ConstraintChecker checker = new ConstraintChecker();

    @BeforeAll
    static void toolkit() {
        InputWorkflowTest.toolkit();
    }

    private <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }

    private void await(Callable<Boolean> ready) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (!fx(ready)) {
            assertTrue(System.nanoTime() < deadline, "Timed out waiting for JavaFX");
            Thread.sleep(30);
        }
    }

    @AfterEach
    void close() throws Exception {
        fx(() -> {
            if (stage != null) {
                if (ownedWindow() != null) ownedWindow().close();
                stage.close();
            }
            Thread.currentThread().setUncaughtExceptionHandler(previousHandler);
            if (fxFailure != null) throw new AssertionError("Uncaught JavaFX error", fxFailure);
            return null;
        });
    }

    private ExamPeriod period() {
        ExamPeriod period = new ExamPeriod(DATE, 1);
        for (int i = 0; i < 4; i++) {
            period.addSlotToDay(DATE, new TimeSlot(DATE, i + 1, LocalTime.of(9 + 2 * i, 0)));
        }
        period.markUnavailable(period.getSlotsByDay().get(DATE).getLast());
        return period;
    }

    // Deliberately return the exams out of order and split the first course across rooms.
    private Schedule schedule(ImportedData data, ExamPeriod period, boolean reverse) {
        Schedule schedule = new Schedule(period);
        var slots = period.getSlotsByDay().get(DATE);
        var course = data.courses().getFirst();
        Exam split = new Exam(course, slots.get(reverse ? 2 : 0));
        var left = new ExamAssignment(data.classrooms().getFirst());
        left.getAssignedStudents().addAll(course.getEnrolledStudents().subList(0, 2));
        var right = new ExamAssignment(data.classrooms().get(1));
        right.getAssignedStudents().add(course.getEnrolledStudents().getLast());
        split.addAssignment(left);
        split.addAssignment(right);
        Exam single = new Exam(data.courses().getLast(), slots.get(reverse ? 0 : 2));
        var third = new ExamAssignment(data.classrooms().getLast());
        third.getAssignedStudents().addAll(single.getCourse().getEnrolledStudents());
        single.addAssignment(third);
        schedule.getExams().addAll(List.of(single, split));
        return schedule;
    }

    private final SchedulerEngine engine = new SchedulerEngine(null, null, checker) {
        @Override public SchedulingResult generate(ImportedData data, ExamPeriod period, SchedulingOptions options,
                                                   BooleanSupplier cancelled) {
            var result = new SchedulingResult();
            result.status = SchedulingResult.Status.SUCCESS;
            result.candidate = schedule(data, period, false);
            return result;
        }

        @Override public AlternativeSearchResult generateAlternatives(ImportedData data, ExamPeriod period,
                SchedulingOptions options, int maxAlternatives, BooleanSupplier cancelled) {
            assertFalse(Platform.isFxApplicationThread());
            var result = new AlternativeSearchResult();
            result.alternatives = List.of(new Schedule(period), schedule(data, period, true));
            result.exhaustive = false;
            return result;
        }

        @Override public List<Schedule> filterByFreeInterval(List<Schedule> alternatives,
                                                              LocalDateTime from, LocalDateTime to) {
            assertEquals(1, alternatives.size());
            assertTrue(alternatives.getFirst().isValid());
            assertEquals(DATE.atTime(9, 0), from);
            assertEquals(DATE.atTime(11, 0), to);
            return List.of();
        }
    };

    private FXMLLoader view(String name) {
        return new FXMLLoader(getClass().getResource("/ui/view/" + name + ".fxml"));
    }

    private Stage show(FXMLLoader fxml) throws Exception {
        Stage window = new Stage();
        Scene scene = new Scene(fxml.load());
        scene.getStylesheets().add(getClass().getResource("/ui/css/aess.css").toExternalForm());
        window.setScene(scene);
        window.show();
        return window;
    }

    private MainController controller() {
        return new MainController(engine, new RelaxationPolicy(), checker, repository) {
            @Override Path chooseSource() { return source; }
            @Override Path chooseDestination(TimetableFile format) { return destination; }
        };
    }

    private void generate() throws Exception {
        files = new ImportRequest(Files.writeString(temp.resolve("rooms.csv"), "ID;Capacity\nC203;2\nC204:2\nM101;4"),
                Files.writeString(temp.resolve("enrollments.csv"), "SE302\n['001','002','003']\nSE303\n['003']"),
                Files.writeString(temp.resolve("students.csv"), "ID\n001\n002\n003\n999"), null);
        fx(() -> {
            main = controller();
            loader = view("MainView");
            loader.setControllerFactory(type -> main);
            stage = show(loader);
            main.importFiles(files);
            main.applyPeriod(period());
            button("runButton").fire();
            return null;
        });
        await(() -> !button("cancelSearch").isVisible());
        fx(() -> {
            assertFalse(button("saveButton").isDisabled(), label("nextStep"));
            return null;
        });
    }

    private Button button(String id) {
        return (Button) stage.getScene().lookup("#" + id);
    }

    private String label(String id) {
        return ((Label) stage.getScene().lookup("#" + id)).getText();
    }

    private ComboBox<?> filter(String name) {
        return (ComboBox<?>) stage.getScene().lookup("#" + name + "Filter");
    }

    private TableView<?> table(String name) {
        return (TableView<?>) stage.getScene().lookup("#" + name + "Table");
    }

    private Object cell(String view, int row, int column) {
        return table(view).getColumns().get(column).getCellData(row);
    }

    @Test
    void splitRoomsStudentLookupAndViewMenuFollowTheSameSchedule() throws Exception {
        generate();
        fx(() -> {
            var menu = (Menu) loader.getNamespace().get("viewMenu");
            var tabs = (TabPane) loader.getNamespace().get("views");
            assertTrue(((RadioMenuItem) menu.getItems().getFirst()).isSelected());
            assertEquals(2, cell("classroom", 0, 4));
            filter("classroom").getSelectionModel().select(1);
            assertEquals(1, cell("classroom", 0, 4));
            menu.getItems().get(1).fire();
            assertEquals(1, tabs.getSelectionModel().getSelectedIndex());
            var editor = filter("student").getEditor();
            editor.setText("003");
            assertEquals("SE302", cell("student", 0, 2));
            assertEquals("C204", cell("student", 0, 3));
            assertEquals("SE303", cell("student", 1, 2));
            assertEquals("M101", cell("student", 1, 3));
            editor.setText("3");
            assertTrue(label("studentInfo").contains("Unknown"));
            assertTrue(table("student").getItems().isEmpty());
            editor.setText("999");
            assertTrue(label("studentInfo").contains("no assigned exams"));
            CheckBox assigned = (CheckBox) table("student").getParent().lookup("#assignedOnly");
            assigned.fire();
            assertEquals(List.of("001", "002", "003"), filter("student").getItems());
            assigned.fire();
            assertTrue(filter("student").getItems().contains("999"));
            tabs.getSelectionModel().select(2);
            assertTrue(((RadioMenuItem) menu.getItems().get(2)).isSelected());
            assertEquals("C203", cell("course", 0, 0));
            assertEquals("C204", cell("course", 1, 0));
            assertEquals(2, cell("course", 0, 1));
            assertEquals(1, cell("course", 1, 1));
            assertTrue(label("courseInfo").contains("120 minutes"));
            assertTrue(label("courseInfo").contains("3 of 3"));
            filter("course").getEditor().setText("SE304");
            assertTrue(table("course").getItems().isEmpty());
            assertTrue(label("courseInfo").contains("Unknown"));
            return null;
        });
    }

    @Test
    void dayIncludesEveryAssignmentFreeAndUnavailableSlots() throws Exception {
        generate();
        fx(() -> {
            assertEquals(5, table("day").getItems().size());
            assertEquals("C203", cell("day", 0, 4));
            assertEquals("C204", cell("day", 1, 4));
            assertEquals("Free", cell("day", 2, 2));
            assertEquals("Unavailable", cell("day", 4, 2));
            filter("slot").getSelectionModel().select(3);
            assertEquals(1, table("day").getItems().size());
            assertEquals("SE303", cell("day", 0, 3));
            assertEquals("Occupied", cell("day", 0, 2));
            filter("slot").getSelectionModel().select(4);
            assertEquals("Unavailable", cell("day", 0, 2));
            assertNull(cell("day", 0, 3));
            return null;
        });
    }

    private void assertCleared() {
        for (String name : List.of("classroom", "student", "course", "day")) {
            assertTrue(table(name).getItems().isEmpty());
            assertTrue(filter(name).getItems().isEmpty());
            assertTrue(label(name + "Info").isEmpty());
        }
        assertTrue(filter("slot").getItems().isEmpty());
        assertTrue(button("saveButton").isDisabled());
        assertTrue(button("compareButton").isDisabled());
        assertTrue(button("exportButton").isDisabled());
    }

    @Test
    void rejectedReplacementRetainsRowsAndAcceptedReplacementClearsThem() throws Exception {
        generate();
        Path bad = Files.writeString(temp.resolve("bad.csv"), "ID;Capacity\nC203;0");
        fx(() -> {
            assertThrows(FileFormatException.class, () -> main.importFiles(new ImportRequest(bad, null, null, null)));
            main.applyPeriod(period());
            assertFalse(button("exportButton").isDisabled());
            for (String name : List.of("classroom", "student", "course", "day")) {
                assertFalse(table(name).getItems().isEmpty());
            }
            main.importFiles(new ImportRequest(files.classroomFile(), null, null, null));
            assertCleared();
            return null;
        });
    }

    private Stage ownedWindow() {
        return Window.getWindows().stream().filter(w -> w instanceof Stage child && child.getOwner() == stage)
                .map(Stage.class::cast).findFirst().orElse(null);
    }

    @Test
    void comparisonRejectsIncompleteCandidatesAndRepublishesAllViews() throws Exception {
        generate();
        fx(() -> {
            filter("student").getSelectionModel().select(2);
            button("compareButton").fire();
            return null;
        });
        await(() -> ownedWindow() != null);
        fx(() -> {
            Scene dialog = ownedWindow().getScene();
            var coverage = ((Label) dialog.lookup("#coverage")).getText();
            assertTrue(coverage.contains("Partial"));
            assertTrue(coverage.endsWith("Rejected  1"));
            var choices = (TableView<?>) dialog.lookup("#choices");
            assertEquals(1, choices.getItems().size());
            assertEquals(2, ((TableView<?>) dialog.lookup("#changes")).getItems().size());
            var filter = (Button) dialog.lookup("#filter");
            var use = (Button) dialog.lookup("#use");
            filter.fire();
            assertTrue(choices.getItems().isEmpty());
            assertTrue(use.isDisabled());
            ((ComboBox<?>) dialog.lookup("#mode")).getSelectionModel().select(1);
            filter.fire();
            assertFalse(use.isDisabled());
            assertEquals(3L, choices.getColumns().get(2).getCellData(0));
            assertEquals("No", choices.getColumns().getLast().getCellData(0));
            ((ComboBox<?>) dialog.lookup("#mode")).getSelectionModel().select(2);
            filter.fire();
            assertTrue(((Label) dialog.lookup("#matches")).getText().contains("0 exam-free"));
            use.fire();
            assertEquals(3, cell("classroom", 0, 1));
            assertEquals("SE303", cell("student", 0, 2));
            assertEquals("M101", cell("student", 0, 3));
            assertTrue(label("courseInfo").contains("13:00"));
            assertEquals("SE303", cell("day", 0, 3));
            return null;
        });
    }

    @Test
    void changingLocationOptionInvalidatesTheValidatedResult() throws Exception {
        generate();
        Platform.runLater(() -> ((Hyperlink) loader.getNamespace().get("optionLink")).fire());
        await(() -> ownedWindow() != null);
        fx(() -> {
            DialogPane panel = (DialogPane) ownedWindow().getScene().getRoot();
            CheckBox location = (CheckBox) panel.lookup("#sameLocation");
            assertFalse(location.isDisabled());
            location.fire();
            ((Button) panel.lookupButton(ButtonType.APPLY)).fire();
            return null;
        });
        fx(() -> {
            assertCleared();
            return null;
        });
    }

    @Test
    void blockingUsesHalfOpenRangesRejectsEmptyPeriodsAndInvalidatesOldRows() throws Exception {
        generate();
        Platform.runLater(() -> ((MenuItem) loader.getNamespace().get("periodItem")).fire());
        await(() -> ownedWindow() != null);
        fx(() -> {
            var dialog = ownedWindow().getScene();
            var error = (Label) dialog.lookup("#error");
            ((Button) dialog.lookup("#clearBlocks")).fire();
            var from = (TextField) dialog.lookup("#blockFrom");
            var block = (Button) dialog.lookup("#blockRange");
            from.setText("15:00");
            block.fire();
            assertTrue(error.getText().contains("later"));
            from.setText("12:00");
            block.fire();
            assertTrue(((TextField) dialog.lookup("#time0")).isEditable());
            assertFalse(((TextField) dialog.lookup("#time1")).isEditable());
            assertTrue(((TextField) dialog.lookup("#time2")).isEditable());
            ((Button) dialog.lookup("#blockDay")).fire();
            var apply = (Button) dialog.lookup("#applyButton");
            apply.fire();
            assertTrue(error.getText().contains("available"));
            var row = dialog.lookup("#time2").getParent();
            ((Button) row.getChildrenUnmodifiable().getLast()).fire();
            assertTrue(((TextField) dialog.lookup("#time2")).isEditable());
            assertFalse(((TextField) dialog.lookup("#time0")).isEditable());
            ((Button) dialog.lookup("#clearBlocks")).fire();
            block.fire();
            apply.fire();
            assertCleared();
            assertTrue(label("slots").contains("Unavailable  1"));
            return null;
        });
    }

    @Test
    void changedStartSelectsFirstDateEvenWhenTheOldSelectionStillExists() throws Exception {
        fx(() -> {
            var fxml = view("PeriodSettings");
            stage = show(fxml);
            var period = new ExamPeriod(DATE, 5);
            fxml.<PeriodSettingsController>getController().configure(new MainController(), period);
            var selection = ((ListView<?>) stage.getScene().lookup("#dates")).getSelectionModel();
            selection.select(3);
            ((TextField) stage.getScene().lookup("#days")).setText("6");
            assertEquals(DATE.plusDays(3), selection.getSelectedItem());
            ((DatePicker) stage.getScene().lookup("#start")).setValue(DATE.plusDays(1));
            assertEquals(DATE.plusDays(1), selection.getSelectedItem());
            return null;
        });
    }

    @Test
    void timeRangeAcceptsMidnightOnlyAsAnEnd() {
        assertEquals(DATE.plusDays(1).atStartOfDay(), TimeRange.parse(DATE, "22:00", "24:00").until());
        for (String input : List.of("24:00", "-1:00", "", "9:5", "12:60", "11:00")) {
            assertThrows(IllegalArgumentException.class, () -> TimeRange.parse(DATE, input, "11:00"));
        }
    }

    @Test
    void manualDiscoveryRequiresBothLocalFilesAndHandlesPackagedLayout() throws Exception {
        Path install = Files.createDirectories(temp.resolve("AESS installation"));
        Path code = install.resolve("app/aess.jar");
        Path help = Files.createDirectories(install.resolve("docs/help"));
        Path html = Files.createFile(help.resolve("index.html"));
        assertNull(HelpController.locate(code, null));
        Files.createFile(help.resolve("help.css"));
        assertEquals(html, HelpController.locate(code, null));
        assertEquals(html, HelpController.locate(temp.resolve("other.jar"), install.resolve("AESS.exe").toString()));
        assertEquals(html, HelpController.locate(install.resolve("target/dist/aess.jar"), null));
    }

    @Test
    void helpOpensBeforeImportWithStylesAndWorkingSectionLinks() throws Exception {
        fx(() -> {
            loader = view("MainView");
            stage = show(loader);
            Platform.runLater(() -> ((MenuItem) loader.getNamespace().get("helpItem")).fire());
            return null;
        });
        await(() -> ownedWindow() != null);
        var web = fx(() -> ((WebView) ownedWindow().getScene().lookup("#manual")).getEngine());
        await(() -> web.getLoadWorker().getState() == Worker.State.SUCCEEDED);
        fx(() -> {
            assertTrue(web.getLocation().startsWith("file:"));
            assertEquals(true, web.executeScript("document.styleSheets[0].cssRules.length > 0"));
            for (String id : List.of("sec-formats", "sec-schedule", "sec-views", "sec-save", "sec-troubleshooting")) {
                web.executeScript("document.querySelector('[data-target=" + id + "]').click()");
                assertEquals(id, web.executeScript("document.querySelector('.section.active').id"));
            }
            ownedWindow().close();
            return null;
        });
    }

    private Path save() throws Exception {
        destination = temp.resolve("timetable.json");
        fx(() -> { button("saveButton").fire(); return null; });
        assertTrue(Files.exists(destination));
        return destination;
    }

    private void openFile(Path file) throws Exception {
        fx(() -> {
            source = file;
            var item = (MenuItem) loader.getNamespace().get("openItem");
            assertFalse(item.isDisable());
            assertEquals(javafx.scene.input.KeyCombination.valueOf("Shortcut+Shift+O"), item.getAccelerator());
            item.fire();
            return null;
        });
        await(() -> !button("cancelSearch").isVisible());
    }

    @Test
    void reopenRefreshesDetailedAndOverviewRowsAndAllowsBothOutputs() throws Exception {
        generate();
        Path file = save();
        String original = Files.readString(file);
        fx(() -> {
            main.importFiles(files);
            assertCleared();
            for (String id : List.of("courseOverview", "dayOverview")) {
                assertTrue(((TableView<?>) stage.getScene().lookup("#" + id)).getItems().isEmpty());
            }
            return null;
        });
        openFile(file);
        fx(() -> {
            assertTrue(label("status").contains("Timetable loaded"));
            assertEquals(2, cell("classroom", 0, 4));
            assertEquals("C203", cell("student", 0, 3));
            assertEquals(1, cell("course", 1, 1));
            assertEquals("Unavailable", cell("day", 4, 2));
            for (String name : List.of("course", "day")) {
                var parent = table(name).getParent();
                ToggleButton toggle = (ToggleButton) parent.lookup("#overview");
                toggle.fire();
                var overview = (TableView<?>) parent.lookup("#" + name + "Overview");
                assertTrue(overview.isVisible());
                assertFalse(table(name).isVisible());
                assertEquals(2, overview.getItems().size());
                assertEquals("C203, C204", overview.getColumns().get(overview.getColumns().size() - 2).getCellData(0));
                assertEquals(3, overview.getColumns().getLast().getCellData(0));
                toggle.fire();
            }
            destination = temp.resolve("copy.json");
            button("saveButton").fire();
            assertEquals(original, Files.readString(destination));
            destination = temp.resolve("copy.csv");
            button("exportButton").fire();
            assertTrue(Files.readString(destination).contains(",1,\"09:00\",\"SE302\",\"C204\",1"));
            return null;
        });
    }

    @Test
    void invalidPreviewNeverReplacesTheValidatedScheduleOrSelection() throws Exception {
        generate();
        String json = Files.readString(save());
        fx(() -> {
            filter("classroom").getSelectionModel().select(1);
            return null;
        });
        openFile(null);
        for (String invalid : List.of(json.replace("C204", "M999"), json.replace("003", "998"),
                json.replace("2026-12-07", "2026-12-08"), json.replace("\"capacity\": 2", "\"capacity\": 1"))) {
            assertNotEquals(json, invalid);
            openFile(Files.writeString(temp.resolve("foreign.json"), invalid));
            await(() -> ownedWindow() != null);
            fx(() -> {
                var preview = ownedWindow().getScene();
                assertNotNull(preview.lookup("#invalidWarning"));
                assertEquals(4, ((TabPane) preview.lookup(".tab-pane")).getTabs().size());
                assertTrue(preview.getRoot().lookupAll(".verified").stream().noneMatch(javafx.scene.Node::isVisible));
                assertNull(preview.lookup("#saveButton"));
                assertNull(preview.lookup("#compareButton"));
                ownedWindow().close();
                assertEquals("C204", filter("classroom").getValue());
                assertEquals(1, cell("classroom", 0, 4));
                assertFalse(button("exportButton").isDisabled());
                return null;
            });
            assertEquals(json, Files.readString(save()));
        }
    }

    @Test
    void malformedFileMissingIdAndInconsistentExamTimeAreRejectedBeforeRendering() throws Exception {
        generate();
        String json = Files.readString(save());
        int exams = json.indexOf("\"exams\"");
        for (String malformed : List.of("{", json.replace("\"C204\"", "null"),
                json.substring(0, exams) + json.substring(exams).replace("09:00", "10:00"),
                json.substring(0, exams) + json.substring(exams).replace("\"slotIndex\": 1", "\"slotIndex\": 7"))) {
            assertNotEquals(json, malformed);
            openFile(Files.writeString(temp.resolve("bad.json"), malformed));
            await(() -> ownedWindow() != null);
            fx(() -> {
                var pane = (DialogPane) ownedWindow().getScene().getRoot();
                assertEquals("Cannot open timetable", pane.getHeaderText());
                ((Button) pane.lookupButton(ButtonType.OK)).fire();
                assertFalse(button("saveButton").isDisabled());
                assertEquals("C204", cell("course", 1, 0));
                return null;
            });
        }
    }

    @Test
    void missingActivePeriodRequiresConfirmationBeforeAdoptingTheSavedDates() throws Exception {
        generate();
        Path file = save();
        fx(() -> {
            stage.close();
            main = controller();
            loader = view("MainView");
            loader.setControllerFactory(type -> main);
            stage = show(loader);
            assertTrue(((MenuItem) loader.getNamespace().get("openItem")).isDisable());
            main.importFiles(files);
            return null;
        });
        for (ButtonType response : List.of(ButtonType.CANCEL, ButtonType.APPLY)) {
            openFile(file);
            await(() -> ownedWindow() != null);
            fx(() -> {
                assertCleared();
                DialogPane pane = (DialogPane) ownedWindow().getScene().getRoot();
                ((Button) pane.lookupButton(response)).fire();
                return null;
            });
            fx(() -> {
                if (response == ButtonType.CANCEL) assertCleared();
                else {
                    assertTrue(label("dates").contains("07 Dec 2026"));
                    assertFalse(button("exportButton").isDisabled());
                    assertEquals("Unavailable", cell("day", 4, 2));
                }
                return null;
            });
        }
    }

    @Test
    void intervalSurvivesRetimingApplyingAndReopeningWithoutBecomingAWholeDayBlock() throws Exception {
        generate();
        Platform.runLater(() -> ((MenuItem) loader.getNamespace().get("periodItem")).fire());
        await(() -> ownedWindow() != null);
        fx(() -> {
            Scene dialog = ownedWindow().getScene();
            ((Button) dialog.lookup("#clearBlocks")).fire();
            ((Button) dialog.lookup("#time1").getParent().getChildrenUnmodifiable().getLast()).fire();
            ((TextField) dialog.lookup("#blockUntil")).setText("14:00");
            ((Button) dialog.lookup("#blockRange")).fire();
            ((TextField) dialog.lookup("#time0")).setText("10:30");
            ((Button) dialog.lookup("#applyButton")).fire();
            assertTrue(label("slots").contains("Unavailable  2"));
            return null;
        });
        Platform.runLater(() -> ((MenuItem) loader.getNamespace().get("periodItem")).fire());
        await(() -> ownedWindow() != null);
        fx(() -> {
            Scene dialog = ownedWindow().getScene();
            assertFalse(((TextField) dialog.lookup("#time0")).isEditable());
            ((Button) dialog.lookup("#time2").getParent().getChildrenUnmodifiable().getLast()).fire();
            ((TextField) dialog.lookup("#days")).setText("2");
            ((Button) dialog.lookup("#applyButton")).fire();
            assertTrue(label("slots").contains("Unavailable  2"));
            return null;
        });
        Platform.runLater(() -> ((MenuItem) loader.getNamespace().get("periodItem")).fire());
        await(() -> ownedWindow() != null);
        fx(() -> {
            assertFalse(ownedWindow().getScene().lookup("#addButton").isDisabled());
            ownedWindow().close();
            return null;
        });
    }

    @Test
    void cancelledOpenDoesNotReplaceThePreviousTimetableOrLeaveCommandsDisabled() throws Exception {
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        repository = new ScheduleRepository() {
            @Override public Schedule loadSchedule(Path path) {
                assertFalse(Platform.isFxApplicationThread());
                started.countDown();
                try {
                    release.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException ignored) {
                    // A completion after cancellation still must be ignored.
                }
                return super.loadSchedule(path);
            }
        };
        generate();
        source = save();
        try {
            fx(() -> {
                filter("classroom").getSelectionModel().select(1);
                ((MenuItem) loader.getNamespace().get("openItem")).fire();
                assertTrue(button("runButton").isDisabled());
                assertTrue(button("exportButton").isDisabled());
                return null;
            });
            assertTrue(started.await(5, TimeUnit.SECONDS));
            fx(() -> { button("cancelSearch").fire(); return null; });
        } finally {
            release.countDown();
        }
        await(() -> !button("cancelSearch").isVisible());
        fx(() -> {
            assertEquals("C204", filter("classroom").getValue());
            assertEquals(1, cell("classroom", 0, 4));
            assertTrue(label("status").contains("Open cancelled"));
            assertFalse(button("compareButton").isDisabled());
            assertFalse(button("saveButton").isDisabled());
            return null;
        });
    }
}
