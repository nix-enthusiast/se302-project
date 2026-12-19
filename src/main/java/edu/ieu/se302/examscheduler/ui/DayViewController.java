package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.*;
import edu.ieu.se302.examscheduler.service.ImportedData;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.converter.LocalDateStringConverter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static edu.ieu.se302.examscheduler.ui.MainController.DATE;
import static edu.ieu.se302.examscheduler.ui.TimetableView.*;

/** Displays every configured slot, including free and unavailable times. */
public class DayViewController implements TimetableView {
    @FXML private ComboBox<LocalDate> dayFilter;
    @FXML private ComboBox<String> slotFilter;
    @FXML private TableView<Row> dayTable;
    @FXML private Label dayInfo;
    @FXML private TableView<ViewRows.DayRow> dayOverview;
    @FXML private ToggleButton overview;
    private Schedule schedule;
    private List<TimeSlot> slots = List.of();

    record Row(TimeSlot slot, String status, String course, String room, Integer students) {}

    @FXML
    private void initialize() {
        overview.setOnAction(event -> updateDates());
        prepare(dayOverview, "No exams on this date.");
        column(dayOverview, "Start", 145, ViewRows.DayRow::start);
        column(dayOverview, "Course", 190, ViewRows.DayRow::courseCode);
        column(dayOverview, "Classrooms", 310, ViewRows.DayRow::rooms);
        column(dayOverview, "Students", 130, ViewRows.DayRow::assigned);
        prepare(dayTable, "No slots configured for this date.");
        column(dayTable, "Slot", 80, row -> row.slot().getSlotIndex());
        column(dayTable, "Start", 100, row -> row.slot().getStartTime());
        column(dayTable, "Status", 135, Row::status).setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                getStyleClass().removeAll("free", "unavailable");
                setText(empty ? null : status);
                if (!empty && "Free".equals(status)) getStyleClass().add("free");
                if (!empty && "Unavailable".equals(status)) getStyleClass().add("unavailable");
            }
        });
        column(dayTable, "Course", 195, Row::course);
        column(dayTable, "Classroom", 180, Row::room);
        column(dayTable, "Students", 100, Row::students);
        dayFilter.setConverter(new LocalDateStringConverter(DATE, DATE));
        dayFilter.valueProperty().addListener((obs, old, date) -> showDate());
        slotFilter.valueProperty().addListener((obs, old, slot) -> showSlots());
    }

    @Override public void refresh(Schedule current, ImportedData inputs) {
        schedule = current;
        updateDates();
    }

    private void updateDates() {
        populate(dayFilter, schedule == null ? List.of() : overview.isSelected()
                ? ViewRows.datesInSchedule(schedule) : schedule.getExamPeriod().getSlotsByDay().keySet());
        showDate();
    }

    private void showDate() {
        LocalDate date = dayFilter.getValue();
        dayOverview.getItems().setAll(date == null || schedule == null ? List.of() : ViewRows.dayRows(schedule, date));
        dayOverview.sort();
        slots = date == null || schedule == null ? List.of()
                : schedule.getExamPeriod().getSlotsByDay().getOrDefault(date, List.of());
        List<String> labels = new ArrayList<>();
        if (date != null && schedule != null) labels.add("All slots");
        for (TimeSlot slot : slots) {
            labels.add("Slot " + slot.getSlotIndex() + "   ·   " + slot.getStartTime());
        }
        populate(slotFilter, labels);
        showSlots();
    }

    private void showSlots() {
        dayTable.getItems().clear();
        dayInfo.setText("");
        if (schedule == null) return;
        int selected = slotFilter.getSelectionModel().getSelectedIndex();
        int exams = 0;
        for (int i = 0; i < slots.size(); i++) {
            if (selected > 0 && selected != i + 1) continue;
            TimeSlot slot = slots.get(i);
            List<Exam> assigned = schedule.getExamsBySlot(slot.getDate(), slot.getSlotIndex());
            if (assigned.isEmpty()) {
                dayTable.getItems().add(new Row(slot, slot.isAvailable() ? "Free" : "Unavailable", null, null, null));
            }
            for (Exam exam : assigned) {
                exams++;
                for (ExamAssignment a : exam.getAssignments()) {
                    dayTable.getItems().add(new Row(slot, "Occupied", exam.getCourse().getCourseCode(),
                            a.getClassroom().getRoomId(), a.getAssignedCount()));
                }
            }
        }
        dayTable.sort();
        dayInfo.setText("Exams shown   " + exams + "     ·     One row per assigned classroom");
    }
}
