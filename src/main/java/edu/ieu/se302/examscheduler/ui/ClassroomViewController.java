package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.*;
import edu.ieu.se302.examscheduler.service.ImportedData;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import edu.ieu.se302.examscheduler.ui.ViewRows.ClassroomRow;

import java.util.List;

import static edu.ieu.se302.examscheduler.ui.TimetableView.*;

/** Lists the assignments in one classroom, counting only the seats used in that room. */
public class ClassroomViewController implements TimetableView {
    @FXML private ComboBox<String> classroomFilter;
    @FXML private TableView<ClassroomRow> classroomTable;
    @FXML private Label classroomInfo;
    @FXML private CheckBox assignedOnly;
    private List<String> allIds = List.of();
    private Schedule schedule;
    private List<Classroom> rooms = List.of();

    @FXML
    private void initialize() {
        assignedOnly.setOnAction(event -> updateChoices());
        prepare(classroomTable, "No exams in this classroom.");
        dateColumn(classroomTable, 220, ClassroomRow::date);
        column(classroomTable, "Slot", 110, ClassroomRow::slot);
        column(classroomTable, "Start", 145, ClassroomRow::start);
        column(classroomTable, "Course", 210, ClassroomRow::courseCode);
        column(classroomTable, "Students in room", 165, ClassroomRow::assigned);
        classroomFilter.valueProperty().addListener((obs, old, id) -> showRoom());
    }

    @Override public void refresh(Schedule current, ImportedData inputs) {
        schedule = current;
        rooms = current == null || inputs == null ? List.of() : inputs.classrooms();
        allIds = rooms.stream().map(Classroom::getRoomId).sorted().toList();
        assignedOnly.setDisable(inputs == null);
        if (current == null || inputs == null) assignedOnly.setSelected(current != null);
        updateChoices();
    }

    private void updateChoices() {
        populate(classroomFilter, schedule != null && assignedOnly.isSelected()
                ? ViewRows.classroomsInSchedule(schedule) : allIds);
        showRoom();
    }

    private void showRoom() {
        classroomTable.getItems().clear();
        classroomInfo.setText("");
        String id = classroomFilter.getValue();
        if (schedule == null || id == null) return;
        classroomTable.getItems().setAll(ViewRows.classroomRows(schedule, id));
        classroomTable.sort();
        int seats = classroomTable.getItems().stream().mapToInt(ClassroomRow::assigned).sum();
        rooms.stream().filter(room -> id.equals(room.getRoomId())).findFirst().ifPresent(room ->
                classroomInfo.setText("Room capacity   " + room.getCapacity() + " seats     ·     Scheduled exams   "
                        + classroomTable.getItems().size() + "     ·     Assigned seats   " + seats));
    }
}
