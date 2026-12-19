package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.*;
import edu.ieu.se302.examscheduler.service.ImportedData;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import edu.ieu.se302.examscheduler.ui.ViewRows.StudentRow;

import java.util.List;

import static edu.ieu.se302.examscheduler.ui.TimetableView.*;

/** Resolves a student ID to chronological exams and individual classroom assignments. */
public class StudentViewController implements TimetableView {
    @FXML private ComboBox<String> studentFilter;
    @FXML private TableView<StudentRow> studentTable;
    @FXML private Label studentInfo;
    @FXML private CheckBox assignedOnly;
    private List<String> allIds = List.of();
    private Schedule schedule;

    @FXML
    private void initialize() {
        assignedOnly.setOnAction(event -> updateChoices());
        prepare(studentTable, "No exams to display.");
        dateColumn(studentTable, 240, StudentRow::date);
        column(studentTable, "Start", 155, StudentRow::start);
        column(studentTable, "Course", 230, StudentRow::courseCode);
        column(studentTable, "Assigned classroom", 210, StudentRow::roomId);
        studentFilter.valueProperty().addListener((obs, old, id) -> showStudent(id));
        studentFilter.getEditor().textProperty().addListener((obs, old, id) -> showStudent(id.strip()));
    }

    @Override public void refresh(Schedule current, ImportedData inputs) {
        schedule = current;
        allIds = current == null || inputs == null ? List.of() : inputs.validStudentIds().stream().sorted().toList();
        assignedOnly.setDisable(inputs == null);
        if (current == null || inputs == null) assignedOnly.setSelected(current != null);
        updateChoices();
    }

    private void updateChoices() {
        populate(studentFilter, schedule != null && assignedOnly.isSelected()
                ? ViewRows.studentsInSchedule(schedule) : allIds);
        showStudent(studentFilter.getValue());
    }

    private void showStudent(String id) {
        studentTable.getItems().clear();
        studentInfo.setText("");
        if (schedule == null) return;
        if (id == null || id.isBlank() || !studentFilter.getItems().contains(id)) {
            studentInfo.setText(id == null || id.isBlank() ? "Enter or select a student ID." : "Unknown student ID.");
            return;
        }
        studentTable.getItems().setAll(ViewRows.studentRows(schedule, id));
        studentTable.sort();
        int count = studentTable.getItems().size();
        studentInfo.setText(count == 0 ? "Known student with no assigned exams."
                : "Assigned exams   " + count);
    }
}
