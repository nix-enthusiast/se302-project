package edu.ieu.se302.examscheduler.ui;

import com.google.gson.JsonParser;
import edu.ieu.se302.examscheduler.model.*;
import edu.ieu.se302.examscheduler.persistence.ScheduleRepository;
import edu.ieu.se302.examscheduler.service.*;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class GenerationWorkflowTest {
    private static final LocalDate DATE = LocalDate.of(2026, 12, 7);
    @TempDir Path temp;
    private Stage stage;
    private FXMLLoader loader;
    private MainController main;
    private Path destination;
    private Path source;
    private ImportRequest files;
    private final AtomicInteger runs = new AtomicInteger();
    private final ConstraintChecker checker = new ConstraintChecker();
    private Schedule candidate;

    @FunctionalInterface
    interface Search {
        SchedulingResult run(ImportedData data, ExamPeriod period, BooleanSupplier cancelled);
    }

    private Search search = (data, period, cancelled) -> success(data, period);
    private final SchedulerEngine engine = new SchedulerEngine(null, null, checker) {
        @Override
        public SchedulingResult generate(ImportedData data, ExamPeriod period, SchedulingOptions options,
                                         BooleanSupplier cancelled) {
            assertFalse(Platform.isFxApplicationThread());
            assertEquals(100_000, options.getMaxSearchNodes());
            assertEquals(30, options.getMaxSearchTime().toSeconds());
            runs.incrementAndGet();
            return search.run(data, period, cancelled);
        }
    };

    @BeforeAll
    static void toolkit() {
        InputWorkflowTest.toolkit();
    }

    private <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }

    private void open(SchedulerEngine scheduler, RelaxationPolicy policy) throws Exception {
        files = new ImportRequest(Files.writeString(temp.resolve("rooms.txt"), "ID;Capacity\nA101;10"),
                Files.writeString(temp.resolve("courses.txt"), "SE302\n['001']"), null, null);
        fx(() -> {
            main = new MainController(scheduler, policy, checker, new ScheduleRepository()) {
                @Override Path chooseSource() { return source; }
                @Override Path chooseDestination(TimetableFile format) {
                    return destination;
                }
            };
            loader = new FXMLLoader(getClass().getResource("/ui/view/MainView.fxml"));
            loader.setControllerFactory(type -> main);
            stage = new Stage();
            Scene scene = new Scene(loader.load());
            scene.getStylesheets().add(getClass().getResource("/ui/css/aess.css").toExternalForm());
            stage.setScene(scene);
            stage.show();
            assertTrue(button("runButton").isDisabled());
            main.importFiles(files);
            assertTrue(button("runButton").isDisabled());
            main.applyPeriod(period());
            assertFalse(button("runButton").isDisabled());
            assertTrue(button("saveButton").isDisabled());
            assertTrue(button("exportButton").isDisabled());
            return null;
        });
    }

    private ExamPeriod period() {
        ExamPeriod period = new ExamPeriod(DATE, 1);
        period.addSlotToDay(DATE, new TimeSlot(DATE, 1, LocalTime.of(9, 0)));
        return period;
    }

    @AfterEach
    void close() throws Exception {
        if (stage != null) fx(() -> { stage.close(); return null; });
    }

    private Button button(String id) {
        return (Button) loader.getNamespace().get(id);
    }

    private String label(String id) throws Exception {
        return fx(() -> ((Label) loader.getNamespace().get(id)).getText());
    }

    private void click(String id) throws Exception {
        fx(() -> { button(id).fire(); return null; });
    }

    private void awaitIdle() throws Exception {
        CompletableFuture<Void> idle = new CompletableFuture<>();
        fx(() -> {
            var progress = (ProgressIndicator) loader.getNamespace().get("progress");
            if (!progress.isVisible()) idle.complete(null);
            else progress.visibleProperty().addListener((obs, old, busy) -> {
                if (!busy) idle.complete(null);
            });
            return null;
        });
        idle.get(40, TimeUnit.SECONDS);
        assertFalse(fx(() -> button("importButton").isDisabled()));
    }

    private void runSearch() throws Exception {
        click("runButton");
        awaitIdle();
    }

    private SchedulingResult success(ImportedData data, ExamPeriod period) {
        SchedulingResult result = new SchedulingResult();
        result.status = SchedulingResult.Status.SUCCESS;
        candidate = new Schedule(period);
        result.candidate = candidate;
        Exam exam = new Exam(data.courses().getFirst(), period.getAllAvailableSlots().getFirst());
        ExamAssignment assignment = new ExamAssignment(data.classrooms().getFirst());
        assignment.getAssignedStudents().addAll(exam.getCourse().getEnrolledStudents());
        exam.addAssignment(assignment);
        candidate.getExams().add(exam);
        return result;
    }

    private SchedulingResult failure(SchedulingResult.FailureKind kind, ImportedData data) {
        SchedulingResult result = new SchedulingResult();
        result.status = SchedulingResult.Status.NO_TIMETABLE;
        result.failureKind = kind;
        result.reasons = List.of("Search detail");
        result.unscheduledCourses = data.courses();
        return result;
    }

    @Test
    void validatedResultWritesRealJsonAndCsvAndPreservesOneBasedSlotNumbers() throws Exception {
        open(engine, new RelaxationPolicy());
        runSearch();
        assertEquals("Validated timetable", label("outcome"));
        assertTrue(candidate.isValid());
        assertFalse(fx(() -> button("saveButton").isDisabled()));
        assertFalse(fx(() -> button("exportButton").isDisabled()));
        click("saveButton"); // cancelled chooser
        assertEquals("Validated timetable", label("outcome"));
        destination = temp; // cannot write to a directory
        click("exportButton");
        assertTrue(label("status").contains("Could not write"));
        assertFalse(fx(() -> button("exportButton").isDisabled()));

        destination = TimetableFile.CSV.withExtension(temp.resolve("timetable"));
        click("exportButton");
        List<String> lines = Files.readAllLines(temp.resolve("timetable.csv"));
        assertEquals("Date,Slot,StartTime,CourseCode,ClassroomID,AssignedStudentCount", lines.getFirst());
        assertEquals("\"2026-12-07\",1,\"09:00\",\"SE302\",\"A101\",1", lines.getLast());
        destination = TimetableFile.JSON.withExtension(temp.resolve("timetable.JSON"));
        click("saveButton");
        var json = JsonParser.parseString(Files.readString(temp.resolve("timetable.JSON"))).getAsJsonObject();
        assertEquals("2026-12-07", json.get("startDate").getAsString());
        var exam = json.getAsJsonArray("exams").get(0).getAsJsonObject();
        assertEquals(1, exam.get("slotIndex").getAsInt());
        assertEquals("001", exam.getAsJsonArray("assignments").get(0).getAsJsonObject()
                .getAsJsonArray("studentIds").get(0).getAsString());
    }

    @Test
    void bothOutputsRevalidateEvenWhenTheFlagIsStillTrue() throws Exception {
        open(engine, new RelaxationPolicy());
        for (String id : List.of("saveButton", "exportButton")) {
            runSearch();
            destination = temp.resolve(id);
            candidate.getExams().clear();
            assertFalse(candidate.isValid());
            candidate.setValid(true); // Simulate a stale flag from a caller bypassing validation.
            assertTrue(candidate.isValid());
            click(id);
            assertFalse(Files.exists(destination));
            assertFalse(candidate.isValid());
            assertTrue(fx(() -> button("saveButton").isDisabled()));
            assertTrue(fx(() -> button("exportButton").isDisabled()));
            assertTrue(label("nextStep").contains("SE302"));
        }
    }

    @Test
    void rejectsInvalidAssignmentsForeignInputsAndAlteredPeriods() throws Exception {
        open(engine, new RelaxationPolicy());
        List<Consumer<Schedule>> edits = List.of(
                s -> s.getExams().getFirst().getAssignments().clear(),
                s -> s.getExams().getFirst().setCourse(new Course("UNKNOWN")),
                s -> s.getExams().getFirst().getTimeSlot().setStartTime(LocalTime.NOON),
                s -> s.getExams().getFirst().getTimeSlot().setDate(DATE.plusDays(1)),
                s -> s.getExamPeriod().markUnavailable(s.getExams().getFirst().getTimeSlot()),
                s -> s.getExams().getFirst().getAssignments().getFirst().getClassroom().setRoomId("X"),
                s -> s.getExams().getFirst().getAssignments().getFirst().getAssignedStudents().add(new Student("X")));
        for (var edit : edits) {
            search = (data, period, cancelled) -> {
                SchedulingResult result = success(data, period);
                edit.accept(result.candidate);
                return result;
            };
            runSearch();
            assertEquals("Generation failed", label("outcome"));
            assertTrue(fx(() -> button("saveButton").isDisabled()));
        }
        search = (data, period, cancelled) -> success(data, period);
        runSearch();
        assertEquals("Validated timetable", label("outcome"));
    }

    @Test
    void noResultKindsRemainDistinctAndNeverPublishAPartialCandidate() throws Exception {
        open(engine, new RelaxationPolicy());
        for (var kind : SchedulingResult.FailureKind.values()) {
            search = (data, period, cancelled) -> failure(kind, data);
            runSearch();
            String outcome = label("outcome");
            switch (kind) {
                case PROVEN_INFEASIBLE -> assertTrue(outcome.contains("No feasible"));
                case SEARCH_COMPLETED_NO_RESULT -> assertTrue(outcome.contains("completed"));
                case SEARCH_LIMIT_REACHED -> assertTrue(outcome.contains("may still be possible"));
                case CANCELLED -> assertTrue(outcome.contains("cancelled"));
            }
            if (kind != SchedulingResult.FailureKind.CANCELLED) {
                assertTrue(label("nextStep").contains("SE302"));
                assertTrue(label("nextStep").contains("Search detail"));
            }
            assertTrue(fx(() -> button("exportButton").isDisabled()));
        }
        search = (data, period, cancelled) -> { throw new UnsupportedOperationException("TODO"); };
        runSearch();
        assertTrue(label("outcome").contains("unavailable"));
        search = (data, period, cancelled) -> { throw new IllegalStateException("Unexpected failure"); };
        runSearch();
        assertTrue(label("nextStep").contains("Unexpected failure"));
    }

    @Test
    void busyCommandsCancellationAndWindowClose() throws Exception {
        open(engine, new RelaxationPolicy());
        for (boolean closing : List.of(false, true)) {
            CountDownLatch entered = new CountDownLatch(1);
            CountDownLatch exited = new CountDownLatch(1);
            search = (data, period, cancelled) -> {
                entered.countDown();
                try {
                    while (!cancelled.getAsBoolean()) Thread.sleep(10);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } finally {
                    exited.countDown();
                }
                return failure(SchedulingResult.FailureKind.CANCELLED, data);
            };
            click("runButton");
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            fx(() -> {
                assertTrue(button("importButton").isDisabled());
                assertTrue(button("runButton").isDisabled());
                assertTrue(((MenuItem) loader.getNamespace().get("periodItem")).isDisable());
                ((MenuItem) loader.getNamespace().get("generate")).fire();
                if (closing) stage.close();
                else button("cancelSearch").fire();
                return null;
            });
            assertTrue(exited.await(5, TimeUnit.SECONDS));
            if (!closing) {
                awaitIdle();
                assertTrue(label("outcome").contains("cancelled"));
            }
        }
        assertEquals(2, runs.get());
    }

    @Test
    void replacementInvalidatesAnInFlightCompletion() throws Exception {
        open(engine, new RelaxationPolicy());
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch returning = new CountDownLatch(1);
        search = (data, period, cancelled) -> {
            entered.countDown();
            try {
                Thread.sleep(5000);
            } catch (InterruptedException ignored) {
                // Simulate a late service result after the caller has cancelled.
            }
            returning.countDown();
            return success(data, period);
        };
        click("runButton");
        assertTrue(entered.await(5, TimeUnit.SECONDS));
        fx(() -> { main.importFiles(files); return null; });
        assertTrue(returning.await(2, TimeUnit.SECONDS));
        awaitIdle();
        assertEquals("No timetable yet", label("outcome"));
        assertTrue(fx(() -> button("saveButton").isDisabled()));
    }

    private void review(int index, boolean apply) throws Exception {
        FutureTask<Void> interaction = new FutureTask<>(() -> {
            Stage dialog = Window.getWindows().stream().filter(w -> w instanceof Stage s && s.getOwner() == stage)
                    .map(Stage.class::cast).findFirst().orElseThrow();
            try {
                Button confirm = (Button) dialog.getScene().lookup("#applyButton");
                assertEquals("Apply and Retry", confirm.getText());
                if (apply) confirm.fire();
            } finally {
                dialog.close();
            }
            return null;
        });
        fx(() -> {
            FlowPane pane = (FlowPane) loader.getNamespace().get("adjustments");
            Button review = (Button) pane.getChildren().get(index);
            Platform.runLater(interaction);
            review.fire();
            return null;
        });
        interaction.get(3, TimeUnit.SECONDS);
    }

    @Test
    void suggestionsAreDraftsUntilConfirmationAndRetryUsesAcceptedData() throws Exception {
        RelaxationPolicy policy = new RelaxationPolicy() {
            @Override public List<RelaxationOption> suggest(SchedulingResult failure, ExamPeriod period,
                                                            ImportedData data) {
                var option = new RelaxationOption();
                option.type = RelaxationOption.Type.ADD_DAY;
                option.count = 1;
                option.description = "Add a day";
                return List.of(option);
            }

            @Override public void apply(ExamPeriod period, RelaxationOption option) {
                period.addDay();
            }
        };
        open(engine, policy);
        search = (data, period, cancelled) -> period.getNumberOfDays() == 1
                ? failure(SchedulingResult.FailureKind.PROVEN_INFEASIBLE, data) : success(data, period);
        runSearch();
        review(1, false);
        assertEquals(1, runs.get());
        assertTrue(label("slots").contains("Days  1"));
        Files.writeString(files.enrollmentFile(), "invalid");
        review(1, true);
        awaitIdle();
        assertEquals(2, runs.get());
        assertTrue(label("slots").contains("Days  2"));
        assertEquals("Validated timetable", label("outcome"));
    }

    @Test
    void suggestedSlotPreservesExistingUnavailableSlots() throws Exception {
        RelaxationPolicy policy = new RelaxationPolicy() {
            @Override public List<RelaxationOption> suggest(SchedulingResult failure, ExamPeriod period,
                                                            ImportedData data) {
                RelaxationOption slot = new RelaxationOption();
                slot.type = RelaxationOption.Type.ADD_SLOT;
                slot.date = DATE;
                slot.startTime = LocalTime.of(13, 0);
                slot.description = "Add an afternoon slot";
                return List.of(slot);
            }

            @Override public void apply(ExamPeriod period, RelaxationOption option) {
                period.addSlotToDay(DATE, new TimeSlot(DATE, 3, option.startTime));
            }
        };
        open(engine, policy);
        ExamPeriod initial = period();
        var blocked = new TimeSlot(DATE, 2, LocalTime.of(11, 0));
        initial.addSlotToDay(DATE, blocked);
        initial.markUnavailable(blocked);
        fx(() -> { main.applyPeriod(initial); return null; });
        search = (data, period, cancelled) -> runs.get() == 1
                ? failure(SchedulingResult.FailureKind.SEARCH_LIMIT_REACHED, data) : success(data, period);
        runSearch();
        review(1, true);
        awaitIdle();
        assertEquals("Validated timetable", label("outcome"));
        assertEquals(2, candidate.getExamPeriod().getAllAvailableSlots().size());
        assertEquals(blocked.getStartTime(), candidate.getExamPeriod().getUnavailableSlots().getFirst().getStartTime());
        assertFalse(candidate.getExamPeriod().getSlotsByDay().get(DATE).get(1).isAvailable());
    }

    @Test
    void adjacentSlotNumbersStillRequireAFreeSlotWhenClockTimesHaveAGap() throws Exception {
        open(engine, new RelaxationPolicy());
        Files.writeString(files.enrollmentFile(), "SE302\n['001']\nSE303\n['001']");
        ExamPeriod withGap = period();
        withGap.addSlotToDay(DATE, new TimeSlot(DATE, 2, LocalTime.of(14, 0)));
        fx(() -> { main.importFiles(files); main.applyPeriod(withGap); return null; });
        search = (data, period, cancelled) -> {
            SchedulingResult result = success(data, period);
            Exam second = new Exam(data.courses().getLast(), period.getAllAvailableSlots().getLast());
            second.getAssignments().addAll(candidate.getExams().getFirst().getAssignments());
            candidate.getExams().add(second);
            return result;
        };
        runSearch();
        assertTrue(label("nextStep").contains("consecutive"));
        assertTrue(fx(() -> button("saveButton").isDisabled()));
    }

    @Test
    void installedEngineGeneratesAndRecovers() throws Exception {
        open(new SchedulerEngine(new ConflictGraphBuilder(), new RoomAssigner(), checker), new RelaxationPolicy());
        runSearch();
        assertEquals("Validated timetable", label("outcome"));
        Files.writeString(files.enrollmentFile(), "SE302\n['001']\nSE303\n['001']");
        fx(() -> { main.importFiles(files); return null; });
        runSearch();
        assertTrue(label("outcome").contains("No feasible"));
        review(1, true);
        awaitIdle();
        assertEquals("Validated timetable", label("outcome"));
        assertTrue(label("nextStep").contains("2 exams"));
        destination = temp.resolve("actual.csv");
        click("exportButton");
        assertEquals(3, Files.readAllLines(destination).size());
    }

    @Test
    void cancelledRegenerationRestoresTheSelectedTabAndPriorOutputs() throws Exception {
        open(engine, new RelaxationPolicy());
        runSearch();
        CountDownLatch started = new CountDownLatch(1);
        search = (data, period, cancelled) -> {
            started.countDown();
            while (!cancelled.getAsBoolean()) java.util.concurrent.locks.LockSupport.parkNanos(1_000_000);
            return null;
        };
        fx(() -> {
            ((TabPane) loader.getNamespace().get("views")).getSelectionModel().select(2);
            button("runButton").fire();
            assertTrue(((MenuItem) loader.getNamespace().get("openItem")).isDisable());
            assertTrue(((TabPane) loader.getNamespace().get("views")).isDisabled());
            return null;
        });
        assertTrue(started.await(5, TimeUnit.SECONDS));
        click("cancelSearch");
        awaitIdle();
        fx(() -> {
            assertTrue(stage.getScene().lookup("#tables").isVisible());
            assertFalse(button("saveButton").isDisabled());
            assertEquals(2, ((TabPane) loader.getNamespace().get("views")).getSelectionModel().getSelectedIndex());
            assertEquals(1, ((TableView<?>) stage.getScene().lookup("#courseTable")).getItems().size());
            return null;
        });
    }

    @Test
    void realEngineRespectsConfiguredNeighborsAndDoesNotWrapMidnight() throws Exception {
        open(new SchedulerEngine(new ConflictGraphBuilder(), new RoomAssigner(), checker), new RelaxationPolicy());
        Files.writeString(files.enrollmentFile(), "SE302\n['001']\nSE303\n['001']");
        fx(() -> { main.importFiles(files); return null; });
        for (List<Integer> hours : List.of(List.of(9, 14), List.of(9, 14, 16), List.of(0, 12, 22))) {
            var draft = new ExamPeriod(DATE, 1);
            int index = 1;
            for (int hour : hours) draft.addSlotToDay(DATE, new TimeSlot(DATE, index++, LocalTime.of(hour, 0)));
            fx(() -> { main.applyPeriod(draft); return null; });
            runSearch();
            if (hours.size() == 2) {
                assertTrue(label("outcome").contains("No feasible"));
                assertFalse(fx(() -> ((MenuItem) loader.getNamespace().get("adjust")).isDisable()));
            } else {
                assertEquals("Validated timetable", label("outcome"));
                destination = temp.resolve("gap.csv");
                click("exportButton");
                String csv = Files.readString(destination);
                assertTrue(csv.contains(",1,") && csv.contains(",3,"));
                assertFalse(csv.contains(",2,\""));
            }
        }
        var end = new TimeSlot(DATE, 12, LocalTime.of(22, 0));
        assertTrue(end.overlapsWith(end));
        assertFalse(new TimeSlot(DATE, 1, LocalTime.MIDNIGHT).isConsecutiveTo(end));
    }

    @Test
    void savedEmptyDatesSurviveReopeningAndResaving() throws Exception {
        open(new SchedulerEngine(new ConflictGraphBuilder(), new RoomAssigner(), checker), new RelaxationPolicy());
        var draft = new ExamPeriod(DATE, 5);
        for (int day = 0; day < 5; day++) {
            LocalDate date = DATE.plusDays(day);
            if (day % 2 == 0) draft.getSlotsByDay().put(date, List.of());
            else draft.addSlotToDay(date, new TimeSlot(date, 1, LocalTime.of(9, 0)));
        }
        fx(() -> { main.applyPeriod(draft); return null; });
        runSearch();
        source = destination = temp.resolve("empty-days.json");
        click("saveButton");
        fx(() -> {
            main.importFiles(files);
            ((MenuItem) loader.getNamespace().get("openItem")).fire();
            return null;
        });
        awaitIdle();
        assertTrue(label("status").contains("Timetable loaded"));
        assertEquals(5, fx(() -> ((ComboBox<?>) stage.getScene().lookup("#dayFilter")).getItems().size()));
        destination = temp.resolve("resaved.json");
        click("saveButton");
        assertEquals(-1L, Files.mismatch(source, destination));
    }

    @Test
    void capacityFailureDoesNotRecommendMoreTimeAndBlockedDatesAreSkipped() throws Exception {
        var policy = new RelaxationPolicy();
        var scheduler = new SchedulerEngine(new ConflictGraphBuilder(), new RoomAssigner(), checker);
        var rooms = List.of(new Classroom("C203", 2), new Classroom("M101", 2));
        rooms.getFirst().setBuildingBlock("C");
        rooms.getLast().setBuildingBlock("M");
        var students = List.of(new Student("001"), new Student("002"), new Student("003"));
        var course = new Course("SE302");
        students.forEach(course::addStudent);
        ImportedData data = new ImportedData(rooms, List.of(course), students,
                java.util.Set.of(), java.util.Set.of(), null, null, null, null);
        var settings = new SchedulingOptions();
        settings.setSameBlockAndFloor(true);
        var draft = period();
        var failure = scheduler.generate(data, draft, settings, () -> false);
        assertTrue(failure.feasibility.insufficientRoomCapacity);
        assertTrue(policy.suggest(failure, draft, data).isEmpty());
        draft.addDay();
        var availability = new Availability();
        availability.blockDay(DATE);
        assertEquals(DATE.plusDays(1), policy.suggestSlot(draft, availability::allows).date);
    }

    @Test
    void modalFileWorkKeepsProcessingEventsOnTheApplicationThread() throws Exception {
        fx(() -> {
            CountDownLatch event = new CountDownLatch(1);
            assertTrue(FxWork.run(stage, "Checking responsiveness", () -> {
                assertFalse(Platform.isFxApplicationThread());
                Platform.runLater(event::countDown);
                return event.await(3, TimeUnit.SECONDS);
            }));
            return null;
        });
    }

    @Test
    void savedBlocksRetainTheirMeaningForNewStartsAndExplicitExceptions() {
        Availability draft = new Availability();
        draft.blockDay(DATE.plusDays(1));
        draft.block(TimeRange.parse(DATE, "19:00", "22:00"));
        draft.blockSlot(DATE, LocalTime.of(11, 0));
        draft.unblock(DATE, LocalTime.of(19, 0), List.of("19:00"));
        ExamPeriod calendar = new ExamPeriod(DATE, 2);
        calendar.addSlotToDay(DATE, new TimeSlot(DATE, 1, LocalTime.of(22, 0)));
        TimeSlot blocked = new TimeSlot(DATE.plusDays(1), 1, LocalTime.NOON);
        calendar.addSlotToDay(blocked.getDate(), blocked);
        calendar.markUnavailable(blocked);
        calendar.setRestrictions(draft.restrictions());
        ExamPeriod copy = new ExamPeriod(calendar);
        Schedule schedule = new Schedule(copy);
        schedule.setValid(true); // Repository fixture isolates serialization from generation.
        var repository = new ScheduleRepository();
        Path file = temp.resolve("blocks.json");
        repository.saveSchedule(schedule, file);
        var reopened = repository.loadSchedule(file);
        assertFalse(reopened.isValid());
        SchedulingInputs.prepareLoaded(reopened);
        var restored = Availability.from(reopened.getExamPeriod());
        assertFalse(restored.allows(DATE, LocalTime.of(20, 0)));
        assertFalse(restored.allows(DATE, LocalTime.of(11, 0)));
        assertTrue(restored.allows(DATE, LocalTime.of(19, 0)));
        assertTrue(restored.allows(DATE, LocalTime.of(22, 0)));
        assertFalse(restored.allows(DATE.plusDays(1), LocalTime.NOON));
        calendar.setRestrictions(List.of());
        assertFalse(SchedulingInputs.samePeriod(calendar, copy));
        blocked.setAvailable(true);
        calendar.setRestrictions(draft.restrictions());
        assertThrows(IllegalArgumentException.class, () -> Availability.from(calendar));
    }

    @Test
    void importsCanRunBeforeTheMainViewIsAttachedToAStage() throws Exception {
        var request = new ImportRequest(Files.writeString(temp.resolve("rooms.txt"), "ID;Capacity\nA101;10"),
                Files.writeString(temp.resolve("courses.txt"), "A\n[01]"), null, null);
        fx(() -> {
            var detached = new FXMLLoader(MainController.class.getResource("/ui/view/MainView.fxml"));
            detached.load();
            MainController controller = detached.getController();
            controller.importFiles(request);
            controller.importFiles(request);
            assertTrue(((Label) detached.getNamespace().get("dataSummary")).getText().contains("1"));
            return null;
        });
    }
}
