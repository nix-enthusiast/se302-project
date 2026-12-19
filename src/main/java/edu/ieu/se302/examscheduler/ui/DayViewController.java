package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Schedule;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Shows all exams scheduled on a selected day.
 *
 * <p>Design Document: Sections 5.4, 8 — UI Layer<br>
 * Owner: Deniz</p>
 */
public class DayViewController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    @FXML private ListView<LocalDate> dateList;
    @FXML private TableView<ViewRows.DayRow> table;

    private Schedule schedule;

    @FXML
    private void initialize() {
        dateList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(LocalDate item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : DATE.format(item));
            }
        });

        TableColumn<ViewRows.DayRow, String> colStart = new TableColumn<>("Start");
        colStart.setCellValueFactory(c -> new SimpleStringProperty(TIME.format(c.getValue().start())));
        colStart.setPrefWidth(60);

        TableColumn<ViewRows.DayRow, String> colCourse = new TableColumn<>("Course");
        colCourse.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().courseCode()));
        colCourse.setPrefWidth(130);

        TableColumn<ViewRows.DayRow, String> colRooms = new TableColumn<>("Rooms");
        colRooms.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().rooms()));
        colRooms.setPrefWidth(180);

        TableColumn<ViewRows.DayRow, String> colSeats = new TableColumn<>("Students");
        colSeats.setCellValueFactory(c -> new SimpleStringProperty(
                String.valueOf(c.getValue().assigned())));
        colSeats.setPrefWidth(80);

        table.getColumns().addAll(colStart, colCourse, colRooms, colSeats);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        dateList.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, date) -> refreshTable(date));
    }

    void configure(Schedule schedule) {
        this.schedule = schedule;
        dateList.getItems().setAll(ViewRows.datesInSchedule(schedule));
        if (!dateList.getItems().isEmpty()) {
            dateList.getSelectionModel().selectFirst();
        } else {
            table.getItems().clear();
        }
    }

    private void refreshTable(LocalDate date) {
        if (date == null || schedule == null) {
            table.getItems().clear();
            return;
        }
        table.getItems().setAll(ViewRows.dayRows(schedule, date));
    }
}
