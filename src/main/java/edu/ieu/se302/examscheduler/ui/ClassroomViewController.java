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
 * Shows all exams scheduled in a selected classroom.
 *
 * <p>Design Document: Sections 5.4, 8 — UI Layer<br>
 * Owner: Deniz</p>
 */
public class ClassroomViewController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    @FXML private ListView<String> roomList;
    @FXML private TableView<ViewRows.ClassroomRow> table;

    private Schedule schedule;

    @FXML
    private void initialize() {
        TableColumn<ViewRows.ClassroomRow, String> colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(c -> new SimpleStringProperty(DATE.format(c.getValue().date())));
        colDate.setPrefWidth(130);

        TableColumn<ViewRows.ClassroomRow, String> colStart = new TableColumn<>("Start");
        colStart.setCellValueFactory(c -> new SimpleStringProperty(TIME.format(c.getValue().start())));
        colStart.setPrefWidth(60);

        TableColumn<ViewRows.ClassroomRow, String> colCourse = new TableColumn<>("Course");
        colCourse.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().courseCode()));
        colCourse.setPrefWidth(140);

        TableColumn<ViewRows.ClassroomRow, String> colStudents = new TableColumn<>("Students");
        colStudents.setCellValueFactory(c -> new SimpleStringProperty(
                String.valueOf(c.getValue().assigned())));
        colStudents.setPrefWidth(80);

        table.getColumns().addAll(colDate, colStart, colCourse, colStudents);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        roomList.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, roomId) -> refreshTable(roomId));
    }

    void configure(Schedule schedule) {
        this.schedule = schedule;
        roomList.getItems().setAll(ViewRows.classroomsInSchedule(schedule));
        if (!roomList.getItems().isEmpty()) {
            roomList.getSelectionModel().selectFirst();
        } else {
            table.getItems().clear();
        }
    }

    private void refreshTable(String roomId) {
        if (roomId == null || schedule == null) {
            table.getItems().clear();
            return;
        }
        table.getItems().setAll(ViewRows.classroomRows(schedule, roomId));
    }
}
