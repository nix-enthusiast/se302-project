package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.*;
import edu.ieu.se302.examscheduler.service.ImportedData;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.util.List;

import static edu.ieu.se302.examscheduler.ui.MainController.DATE;
import static edu.ieu.se302.examscheduler.ui.TimetableView.*;

/** Shows the exam time and a separate row for each assigned classroom. */
public class CourseViewController implements TimetableView {
    @FXML private ComboBox<String> courseFilter;
    @FXML private TableView<ExamAssignment> courseTable;
    @FXML private Label courseInfo;
    @FXML private TableView<ViewRows.CourseRow> courseOverview;
    private Schedule schedule;

    @FXML
    private void initialize() {
        prepare(courseOverview, "No exams to display.");
        column(courseOverview, "Course", 150, ViewRows.CourseRow::courseCode);
        dateColumn(courseOverview, 200, ViewRows.CourseRow::date);
        column(courseOverview, "Start", 100, ViewRows.CourseRow::start);
        column(courseOverview, "Classrooms", 270, ViewRows.CourseRow::rooms);
        column(courseOverview, "Students", 110, ViewRows.CourseRow::assigned);
        prepare(courseTable, "No classroom assignments to display.");
        column(courseTable, "Assigned classroom", 285, a -> a.getClassroom().getRoomId());
        column(courseTable, "Assigned students", 245, ExamAssignment::getAssignedCount);
        column(courseTable, "Room capacity", 215, a -> a.getClassroom().getCapacity());
        courseFilter.valueProperty().addListener((obs, old, code) -> showCourse(code));
        courseFilter.getEditor().textProperty().addListener((obs, old, code) -> showCourse(code.strip()));
    }

    @Override public void refresh(Schedule current, ImportedData inputs) {
        schedule = current;
        courseOverview.getItems().setAll(current == null ? List.of() : ViewRows.courseRows(current));
        courseOverview.sort();
        populate(courseFilter, current == null ? List.of() : inputs == null
                ? courseOverview.getItems().stream().map(ViewRows.CourseRow::courseCode).distinct().sorted().toList()
                : inputs.validCourseCodes().stream().sorted().toList());
        showCourse(courseFilter.getValue());
    }

    private void showCourse(String code) {
        courseTable.getItems().clear();
        courseInfo.setText("");
        if (schedule == null) return;
        if (code == null || code.isBlank()) {
            courseInfo.setText("Enter or select a course code.");
            return;
        }
        Exam exam = schedule.getExamsByCourse(code);
        if (exam == null) {
            courseInfo.setText(courseFilter.getItems().contains(code) ? "No exam for this course." : "Unknown course code.");
            return;
        }
        int enrolled = exam.getCourse().getEnrollmentCount();
        courseTable.getItems().setAll(exam.getAssignments());
        courseTable.sort();
        if (exam.getTotalAssignedSeats() != enrolled) {
            courseInfo.setText("Room assignments do not match enrollment. Generate again.");
            return;
        }
        TimeSlot slot = exam.getTimeSlot();
        courseInfo.setText("%s    ·    Start  %s    ·    %d minutes    ·    %d of %d students assigned".formatted(
                DATE.format(slot.getDate()), slot.getStartTime(), slot.getDurationMinutes(),
                exam.getTotalAssignedSeats(), enrolled));
    }
}
