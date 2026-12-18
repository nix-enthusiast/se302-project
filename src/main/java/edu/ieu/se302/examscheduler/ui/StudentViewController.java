package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Schedule;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Shows all exams for a selected student.
 *
 * <p>Design Document: Sections 5.4, 8 — UI Layer<br>
 * Owner: Deniz</p>
 */
public class StudentViewController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    @FXML private ListView<String> studentList;
    @FXML private TableView<ViewRows.StudentRow> table;

    private Schedule schedule;

    @FXML
    private void initialize() {
        TableColumn<ViewRows.StudentRow, String> colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(c -> new SimpleStringProperty(DATE.format(c.getValue().date())));
        colDate.setPrefWidth(130);

        TableColumn<ViewRows.StudentRow, String> colStart = new TableColumn<>("Start");
        colStart.setCellValueFactory(c -> new SimpleStringProperty(TIME.format(c.getValue().start())));
        colStart.setPrefWidth(60);

        TableColumn<ViewRows.StudentRow, String> colCourse = new TableColumn<>("Course");
        colCourse.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().courseCode()));
        colCourse.setPrefWidth(140);

        TableColumn<ViewRows.StudentRow, String> colRoom = new TableColumn<>("Room");
        colRoom.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().roomId()));
        colRoom.setPrefWidth(80);

        table.getColumns().addAll(colDate, colStart, colCourse, colRoom);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        studentList.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, studentId) -> refreshTable(studentId));
    }

    void configure(Schedule schedule) {
        this.schedule = schedule;
        studentList.getItems().setAll(ViewRows.studentsInSchedule(schedule));
        if (!studentList.getItems().isEmpty()) {
            studentList.getSelectionModel().selectFirst();
        } else {
            table.getItems().clear();
        }
    }

    private void refreshTable(String studentId) {
        if (studentId == null || schedule == null) {
            table.getItems().clear();
            return;
        }
        table.getItems().setAll(ViewRows.studentRows(schedule, studentId));
    }
}
