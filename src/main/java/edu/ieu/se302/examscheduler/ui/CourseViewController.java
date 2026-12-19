package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Schedule;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Shows every exam in the timetable, one row per course.
 *
 * <p>Design Document: Sections 5.4, 8 — UI Layer<br>
 * Owner: Deniz</p>
 */
public class CourseViewController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    @FXML private TableView<ViewRows.CourseRow> table;

    @FXML
    private void initialize() {
        TableColumn<ViewRows.CourseRow, String> colCourse = new TableColumn<>("Course");
        colCourse.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().courseCode()));
        colCourse.setPrefWidth(130);

        TableColumn<ViewRows.CourseRow, String> colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(c -> new SimpleStringProperty(DATE.format(c.getValue().date())));
        colDate.setPrefWidth(130);

        TableColumn<ViewRows.CourseRow, String> colStart = new TableColumn<>("Start");
        colStart.setCellValueFactory(c -> new SimpleStringProperty(TIME.format(c.getValue().start())));
        colStart.setPrefWidth(60);

        TableColumn<ViewRows.CourseRow, String> colRooms = new TableColumn<>("Rooms");
        colRooms.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().rooms()));
        colRooms.setPrefWidth(160);

        TableColumn<ViewRows.CourseRow, String> colSeats = new TableColumn<>("Students");
        colSeats.setCellValueFactory(c -> new SimpleStringProperty(
                String.valueOf(c.getValue().assigned())));
        colSeats.setPrefWidth(80);

        table.getColumns().addAll(colCourse, colDate, colStart, colRooms, colSeats);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
    }

    void configure(Schedule schedule) {
        table.getItems().setAll(ViewRows.courseRows(schedule));
    }
}
