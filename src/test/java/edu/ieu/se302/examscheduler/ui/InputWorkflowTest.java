package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import edu.ieu.se302.examscheduler.service.ImportRequest;
import edu.ieu.se302.examscheduler.service.ImportedData;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class InputWorkflowTest {
    private static final LocalDate FRIDAY = LocalDate.of(2026, 12, 18);
    @TempDir Path temp;
    private MainController main;
    private Parent root;
    private Stage dialog;
    private Path choice;
    private File initialDirectory;

    @BeforeAll
    static void toolkit() {
        assumeFalse(java.awt.GraphicsEnvironment.isHeadless(), "JavaFX needs a desktop");
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException alreadyRunning) {
            // A previous JavaFX test may have started the shared toolkit.
        }
        Platform.setImplicitExit(false);
    }

    @FunctionalInterface
    interface Scenario {
        void run() throws Exception;
    }

    private void onFx(Scenario scenario) throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            var loader = loader("MainView");
            root = loader.load();
            main = loader.getController();
            new Scene(root);
            root.applyCss();
            dialog = new Stage();
            try {
                scenario.run();
            } finally {
                dialog.close();
            }
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }

    private FXMLLoader loader(String view) {
        return new FXMLLoader(getClass().getResource("/ui/view/" + view + ".fxml"));
    }

    private void show(FXMLLoader loader) throws Exception {
        Scene scene = new Scene(loader.<Parent>load());
        scene.getStylesheets().add(getClass().getResource("/ui/css/aess.css").toExternalForm());
        dialog.setScene(scene);
    }

    private void importDialog() throws Exception {
        var loader = loader("ImportDialog");
        // Replace only the native picker. The form, parsers and importer are real.
        loader.setControllerFactory(type -> new ImportController() {
            @Override File chooseFile(FileChooser chooser) {
                initialDirectory = chooser.getInitialDirectory();
                return choice == null ? null : choice.toFile();
            }
        });
        show(loader);
        loader.<ImportController>getController().configure(main, (ImportedData) state("data"));
        dialog.show();
    }

    private void periodDialog() throws Exception {
        var loader = loader("PeriodSettings");
        show(loader);
        loader.<PeriodSettingsController>getController().configure(main, (ExamPeriod) state("period"));
        dialog.show();
    }

    private <T> T control(String id, Class<T> type) {
        return type.cast(dialog.getScene().lookup("#" + id));
    }

    private void browse(String field, Path file) {
        choice = file;
        TextField display = control(field, TextField.class);
        GridPane grid = (GridPane) display.getParent();
        ((Button) grid.getChildren().get(grid.getChildren().indexOf(display) + 1)).fire();
    }

    private void click(String id) {
        control(id, Button.class).fire();
    }

    private void cancel() {
        dialog.getScene().getRoot().lookupAll(".button").stream()
                .filter(node -> node instanceof Button b && b.isCancelButton())
                .map(Button.class::cast).findFirst().orElseThrow().fire();
        assertFalse(dialog.isShowing());
    }

    private String error() {
        assertTrue(dialog.isShowing());
        return control("error", Label.class).getText();
    }

    // Inspect private state and simulate a previously published result without adding a production setter.
    private Object state(String name) throws Exception {
        var field = MainController.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(main);
    }

    private Schedule seedResults() throws Exception {
        var schedule = new Schedule((ExamPeriod) state("period"));
        var current = MainController.class.getDeclaredField("validatedSchedule");
        current.setAccessible(true);
        current.set(main, schedule);
        var alternatives = MainController.class.getDeclaredField("alternatives");
        alternatives.setAccessible(true);
        alternatives.set(main, List.of(schedule));
        return schedule;
    }

    private void assertCleared() throws Exception {
        assertNull(state("validatedSchedule"));
        assertEquals(List.of(), state("alternatives"));
        assertTrue(root.lookup("#views").isDisabled());
    }

    @Test
    void startupHasOnlyInputCommandsAndNoResults() throws Exception {
        onFx(() -> {
            assertNull(state("data"));
            assertNull(state("period"));
            assertCleared();
            TabPane views = (TabPane) root.lookup("#views");
            assertEquals(4, views.getTabs().size());
            MenuBar menu = (MenuBar) root.lookup(".menu-bar");
            assertEquals(4, menu.getMenus().get(2).getItems().size());
            assertTrue(menu.getMenus().get(2).getItems().stream().allMatch(MenuItem::isDisable));
            ToolBar bar = (ToolBar) root.lookup(".tool-bar");
            assertEquals(List.of("Import Data", "Exam Period"), bar.getItems().stream()
                    .filter(n -> n instanceof Button && !n.isDisabled()).map(n -> ((Button) n).getText()).toList());
            assertNotNull(menu.getMenus().getFirst().getItems().getFirst().getOnAction());
        });
    }

    @Test
    void requiredImportAndIndependentOptionalChecks() throws Exception {
        Path rooms = Files.writeString(temp.resolve("rooms.txt"), "Room;Capacity\nC203;40\nM504:60");
        Path courses = Files.writeString(temp.resolve("classes.txt"), "SE302\n['001']");
        Path ids = Files.writeString(temp.resolve("ids.txt"), "Student\n001");
        Path codes = Files.writeString(temp.resolve("codes.txt"), "Course\nSE302");
        onFx(() -> {
            importDialog();
            browse("rooms", rooms);
            browse("rooms", null);
            click("submitButton");
            assertTrue(error().contains("both"));
            browse("enrollments", courses);
            assertEquals(temp.toFile(), initialDirectory);
            click("submitButton");
            assertFalse(dialog.isShowing());
            ImportedData first = (ImportedData) state("data");
            assertEquals(100, first.totalCapacity());
            assertEquals("001", first.students().getFirst().getStudentId());
            assertNull(first.studentListFile());
            assertNull(first.courseListFile());
            importDialog();
            click("submitButton");
            assertTrue(error().contains("replacement"));
            browse("students", ids);
            click("submitButton");
            assertEquals(ids, ((ImportedData) state("data")).studentListFile());
            importDialog();
            browse("courses", codes);
            click("submitButton");
            ImportedData both = (ImportedData) state("data");
            assertEquals(ids, both.studentListFile());
            assertEquals(codes, both.courseListFile());
            assertEquals(rooms, both.classroomFile());
            assertEquals(courses, both.enrollmentFile());
            assertTrue(((Label) root.lookup("#dataSummary")).getText().contains("2 classrooms"));
        });
    }

    @Test
    void failedBatchAndCancelKeepResultsWhileSamePathReplacementClearsThem() throws Exception {
        Path rooms = Files.writeString(temp.resolve("rooms.txt"), "Room;Capacity\nC203;40");
        Path courses = Files.writeString(temp.resolve("courses.txt"), "SE302\n['001']");
        Path bad = Files.writeString(temp.resolve("invalid.txt"), "Room;Capacity\nC203;zero");
        Path other = Files.writeString(temp.resolve("other.txt"), "SE303\n['002']");
        onFx(() -> {
            main.importFiles(new ImportRequest(rooms, courses, null, null));
            periodDialog();
            click("applyButton");
            Object accepted = state("data");
            Object period = state("period");
            Schedule schedule = seedResults();
            importDialog();
            browse("rooms", bad);
            browse("enrollments", other);
            click("submitButton");
            assertTrue(error().contains("invalid.txt, line 2: Capacity"));
            assertSame(accepted, state("data"));
            cancel();
            assertSame(period, state("period"));
            assertSame(schedule, state("validatedSchedule"));
            assertEquals(List.of(schedule), state("alternatives"));
            Files.writeString(rooms, "Room;Capacity\nC203:45");
            importDialog();
            browse("rooms", rooms);
            click("submitButton");
            assertCleared();
            assertSame(period, state("period"));
            assertEquals(45, ((ImportedData) state("data")).totalCapacity());
            assertEquals(courses, ((ImportedData) state("data")).enrollmentFile());
        });
    }

    @Test
    void badEnrollmentAndUnknownReferencesCanBeCorrectedInPlace() throws Exception {
        Path rooms = Files.writeString(temp.resolve("rooms.txt"), "ID;Capacity\nC203;40");
        Path enrollments = Files.writeString(temp.resolve("attendance.txt"), "");
        Path ids = Files.writeString(temp.resolve("ids.txt"), "ID\n002");
        Path codes = Files.writeString(temp.resolve("codes.txt"), "Code\nSE303");
        onFx(() -> {
            importDialog();
            browse("rooms", rooms);
            browse("enrollments", enrollments);
            click("submitButton");
            assertTrue(error().contains("attendance.txt"));
            assertFalse(error().contains("line 0"));
            Files.writeString(enrollments, "SE302\n[']");
            click("submitButton");
            assertTrue(error().contains("attendance.txt"));
            Files.writeString(enrollments, "SE302\n['001']");
            browse("courses", codes);
            click("submitButton");
            assertTrue(error().contains("line 1: Unknown course"));
            Files.writeString(codes, "Code\nSE302");
            browse("students", ids);
            click("submitButton");
            assertTrue(error().contains("line 2: Unknown student"));
            assertNull(state("data"));
            Files.writeString(ids, "ID\n001");
            click("submitButton");
            assertFalse(dialog.isShowing());
            assertNotNull(state("data"));
        });
    }

    @Test
    void periodDraftRejectsInvalidDatesTimesAndOverlapAcrossDays() throws Exception {
        onFx(() -> {
            periodDialog();
            control("start", DatePicker.class).setValue(null);
            assertTrue(control("applyButton", Button.class).isDisabled());
            control("start", DatePicker.class).setValue(FRIDAY);
            for (String value : List.of("0", "-1", "3.5", "2147483647")) {
                control("days", TextField.class).setText(value);
                assertTrue(control("applyButton", Button.class).isDisabled());
            }
            control("days", TextField.class).setText("2");
            var dates = control("dates", ListView.class).getSelectionModel();
            assertEquals(FRIDAY, dates.getSelectedItem());
            for (String value : List.of("9:00", "24:00", "09:60", "23:00", "11:00", "09:01")) {
                control("time0", TextField.class).setText(value);
                dates.select(1);
                assertEquals("10:00", control("time0", TextField.class).getText());
                click("applyButton");
                assertTrue(error().contains("18 Dec 2026"));
                assertEquals(FRIDAY, dates.getSelectedItem());
                assertNull(state("period"));
            }
            control("time0", TextField.class).setText("09:00");
            click("addButton");
            control("time5", TextField.class).setText("07:00");
            click("applyButton");
            assertFalse(dialog.isShowing());
            ExamPeriod period = (ExamPeriod) state("period");
            List<TimeSlot> slots = period.getSlotsByDay().get(FRIDAY);
            assertEquals(6, slots.size());
            assertEquals(1, slots.getFirst().getSlotIndex());
            assertEquals(LocalTime.of(7, 0), slots.getFirst().getStartTime());
            assertEquals(120, slots.getFirst().getDurationMinutes());
            assertEquals(4, period.getSlotsByDay().get(FRIDAY.plusDays(1)).size());
        });
    }

    @Test
    void emptyPeriodIsRejectedAndAnEmptyDayStaysEmpty() throws Exception {
        onFx(() -> {
            periodDialog();
            control("start", DatePicker.class).setValue(FRIDAY);
            control("days", TextField.class).setText("1");
            for (int i = 0; i < 5; i++) {
                removeFirstSlot();
            }
            click("applyButton");
            assertTrue(error().contains("at least one"));
            assertNull(state("period"));
            control("days", TextField.class).setText("2");
            click("applyButton");
            assertFalse(dialog.isShowing());
            periodDialog();
            assertNull(control("time0", TextField.class));
            click("addButton");
            control("time0", TextField.class).setText("22:00");
            click("applyButton");
            assertEquals(LocalTime.of(22, 0), ((ExamPeriod) state("period"))
                    .getSlotsByDay().get(FRIDAY).getFirst().getStartTime());
        });
    }

    private void removeFirstSlot() {
        Parent row = control("time0", TextField.class).getParent();
        ((Button) row.getChildrenUnmodifiable().getLast()).fire();
    }

    @Test
    void reopeningCancelAndUnchangedApplyPreservePeriodAndResults() throws Exception {
        onFx(() -> {
            periodDialog();
            control("start", DatePicker.class).setValue(FRIDAY);
            control("time0", TextField.class).setText("08:30");
            click("applyButton");
            Object accepted = state("period");
            Schedule schedule = seedResults();
            periodDialog();
            control("time0", TextField.class).setText("07:00");
            cancel();
            periodDialog();
            assertEquals("08:30", control("time0", TextField.class).getText());
            click("applyButton");
            assertSame(accepted, state("period"));
            assertSame(schedule, state("validatedSchedule"));
            periodDialog();
            removeFirstSlot();
            click("applyButton");
            assertCleared();
            assertNotSame(accepted, state("period"));
            assertEquals(4, ((ExamPeriod) state("period")).getSlotsByDay().get(FRIDAY).size());
        });
    }
}
