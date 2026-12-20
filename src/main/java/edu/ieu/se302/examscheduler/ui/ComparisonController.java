package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Exam;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import edu.ieu.se302.examscheduler.service.SchedulerEngine;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.converter.LocalDateStringConverter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.function.Consumer;

import static edu.ieu.se302.examscheduler.ui.MainController.DATE;
import static edu.ieu.se302.examscheduler.ui.TimetableView.*;

/** Compares validated timetables and delegates interval queries to the scheduler. */
public class ComparisonController {
    @FXML private Label coverage;
    @FXML private Label error;
    @FXML private Label matches;
    @FXML private ComboBox<LocalDate> date;
    @FXML private ComboBox<String> mode;
    @FXML private TextField from;
    @FXML private TextField until;
    @FXML private TableView<Choice> choices;
    @FXML private TableView<Change> changes;
    @FXML private Button use;

    private List<Choice> all;
    private List<Schedule> free = List.of();
    private TableColumn<Choice, String> freeColumn;
    private SchedulerEngine engine;
    private Consumer<Schedule> publish;

    record Change(String course, String current, String proposed) {}
    record Choice(int number, Schedule schedule, long days, long rooms, List<Change> changes) {}

    @FXML private void initialize() {
        date.setConverter(new LocalDateStringConverter(DATE, DATE));
        mode.getItems().addAll("Exam-free interval", "Exams in interval", "Check all alternatives");
        mode.getSelectionModel().selectFirst();
        prepare(choices, "No validated alternatives match.");
        column(choices, "Alternative", 150, choice ->
                choice.changes().isEmpty() ? "Current times" : Integer.toString(choice.number()));
        column(choices, "Exam days", 140, Choice::days);
        column(choices, "Rooms used", 155, Choice::rooms);
        column(choices, "Rescheduled exams", 210, choice -> choice.changes().size());
        freeColumn = column(choices, "Exam-free", 135, choice -> free.contains(choice.schedule()) ? "Yes" : "No");
        prepare(changes, "No changes to exam times.");
        column(changes, "Course", 180, Change::course);
        column(changes, "Current", 265, Change::current);
        column(changes, "Selected", 265, Change::proposed);
        var selection = choices.getSelectionModel().selectedItemProperty();
        use.disableProperty().bind(selection.isNull());
        selection.addListener((obs, old, item) -> changes.getItems().setAll(item == null ? List.of() : item.changes()));
    }

    void configure(Schedule current, List<Schedule> valid, boolean exhaustive, int rejected,
                   SchedulerEngine engine, Consumer<Schedule> publish) {
        this.engine = engine;
        this.publish = publish;
        String scope = exhaustive ? "Slot search complete · Room search bounded" : "Partial search · Some possibilities were not examined";
        coverage.setText(scope + "     ·     Validated  " + valid.size() + "     ·     Rejected  " + rejected);
        populate(date, current.getExamPeriod().getSlotsByDay().keySet());
        var baseline = new HashMap<String, String>();
        for (Exam exam : current.getExams()) {
            baseline.put(exam.getCourse().getCourseCode(), when(exam.getTimeSlot()));
        }
        all = new ArrayList<>();
        for (Schedule schedule : valid) {
            List<Change> moves = new ArrayList<>();
            for (Exam exam : schedule.getExams()) {
                String code = exam.getCourse().getCourseCode();
                String original = baseline.get(code);
                String selected = when(exam.getTimeSlot());
                if (!original.equals(selected)) moves.add(new Change(code, original, selected));
            }
            long days = schedule.getExams().stream().map(e -> e.getTimeSlot().getDate()).distinct().count();
            long rooms = schedule.getExams().stream().flatMap(e -> e.getAssignments().stream())
                    .map(a -> a.getClassroom().getRoomId()).distinct().count();
            all.add(new Choice(all.size() + 1, schedule, days, rooms, moves));
        }
        reset();
    }

    private String when(TimeSlot slot) {
        return DATE.format(slot.getDate()) + "   " + slot.getStartTime();
    }

    @FXML private void reset() {
        freeColumn.setVisible(false);
        show(all);
        matches.setText("Showing all validated alternatives");
    }

    @FXML private void filter() {
        try {
            TimeRange interval = TimeRange.parse(date.getValue(), from.getText(), until.getText());
            List<Schedule> schedules = all.stream().map(Choice::schedule).toList();
            free = FxWork.run(choices.getScene().getWindow(), "Checking alternatives…",
                    () -> engine.filterByFreeInterval(schedules, interval.from(), interval.until()));
            freeColumn.setVisible(true);
            int selected = mode.getSelectionModel().getSelectedIndex();
            show(selected == 2 ? all : all.stream().filter(c -> free.contains(c.schedule()) == (selected == 0)).toList());
            choices.refresh();
            String count = selected == 2
                    ? "%d exam-free   ·   %d with exams".formatted(free.size(), all.size() - free.size())
                    : "%d of %d match   ·   %s".formatted(choices.getItems().size(), all.size(), mode.getValue());
            matches.setText("%s   ·   %s   ·   %s – %s".formatted(count, DATE.format(date.getValue()),
                    from.getText().strip(), until.getText().strip()));
        } catch (RuntimeException ex) {
            freeColumn.setVisible(false);
            show(List.of());
            matches.setText("");
            error.setText(ex.getMessage() == null ? "Could not filter the alternatives." : ex.getMessage());
            error.setVisible(true);
        }
    }

    private void show(List<Choice> rows) {
        error.setVisible(false);
        choices.getSelectionModel().clearSelection();
        choices.getItems().setAll(rows);
        choices.sort();
        choices.getSelectionModel().selectFirst();
    }

    @FXML private void select() {
        Choice choice = choices.getSelectionModel().getSelectedItem();
        if (choice != null) {
            close();
            publish.accept(choice.schedule());
        }
    }

    @FXML private void close() {
        use.getScene().getWindow().hide();
    }
}
