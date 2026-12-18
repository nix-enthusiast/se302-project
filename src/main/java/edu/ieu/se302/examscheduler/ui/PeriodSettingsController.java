package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.converter.LocalDateStringConverter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.*;

import static edu.ieu.se302.examscheduler.ui.MainController.DATE;
import static edu.ieu.se302.examscheduler.ui.MainController.text;

public class PeriodSettingsController {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
            .withResolverStyle(ResolverStyle.STRICT);
    private static final int MINUTES_PER_DAY = 24 * 60;

    @FXML private DatePicker start;
    @FXML private TextField days;
    @FXML private ListView<LocalDate> dates;
    @FXML private VBox editor;
    @FXML private Label dayTitle;
    @FXML private ScrollPane scroll;
    @FXML private VBox rows;
    @FXML private Label error;
    @FXML private Button applyButton;

    private MainController main;
    private boolean retry;
    // Keep raw text, including incomplete edits, across date changes. No shared mutable slots.
    private final Map<LocalDate, List<String>> draft = new HashMap<>();
    // A recovery draft must not silently reopen a slot the accepted period blocks.
    private final Map<LocalDate, Set<String>> unavailable = new HashMap<>();

    void configure(MainController main, ExamPeriod current) {
        this.main = main;
        start.setConverter(new LocalDateStringConverter(DATE, DATE));
        start.setValue(current == null ? LocalDate.now() : current.getStartDate());
        days.setText(current == null ? "5" : Integer.toString(current.getNumberOfDays()));
        if (current != null) {
            current.getSlotsByDay().forEach((date, slots) -> {
                List<String> times = new ArrayList<>();
                for (TimeSlot slot : slots) {
                    String time = TIME.format(slot.getStartTime());
                    times.add(time);
                    if (!slot.isAvailable() || current.getUnavailableSlots().contains(slot)) {
                        unavailable.computeIfAbsent(date, ignored -> new HashSet<>()).add(time);
                    }
                }
                draft.put(date, times);
            });
        }
        dates.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setText(empty ? null : DATE.format(date));
            }
        });
        dates.getSelectionModel().selectedItemProperty().addListener((obs, old, date) -> {
            if (date != null) {
                scroll.setVvalue(0);
                showDay(date);
            }
        });
        days.textProperty().addListener((obs, old, value) -> refreshDates());
        start.valueProperty().addListener((obs, old, value) -> refreshDates());
        refreshDates();
    }

    private void refreshDates() {
        int count;
        try {
            count = Integer.parseInt(days.getText().strip());
        } catch (NumberFormatException ex) {
            count = 0;
        }
        LocalDate first = start.getValue();
        // Bound allocation when a pasted value would materialize millions of days.
        boolean oversized = count > 10_000 || (first != null && first.toEpochDay() + count - 1 > LocalDate.MAX.toEpochDay());
        boolean invalid = first == null || count < 1 || oversized;
        applyButton.setDisable(invalid);
        editor.setDisable(invalid);
        dates.setDisable(invalid);
        if (invalid) {
            error.setText(text(oversized ? "large.range" : "bad.range"));
            return;
        }
        error.setText("");
        LocalDate selected = dates.getSelectionModel().getSelectedItem();
        LocalDate prevFirst = dates.getItems().isEmpty() ? null : dates.getItems().get(0);
        List<LocalDate> range = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            range.add(first.plusDays(i));
        }
        dates.getItems().setAll(range);
        boolean startChanged = !first.equals(prevFirst);
        dates.getSelectionModel().select(
                !startChanged && range.contains(selected) ? selected : first);
        dates.scrollTo(dates.getSelectionModel().getSelectedIndex());
    }

    private static List<String> defaults(LocalDate date) {
        return new ArrayList<>(date.getDayOfWeek().getValue() >= 6
                ? List.of("10:00", "12:00", "14:00", "16:00")
                : List.of("09:00", "11:00", "13:00", "15:00", "17:00"));
    }

    private void showDay(LocalDate date) {
        dayTitle.setText(DATE.format(date));
        rows.getChildren().clear();
        List<String> times = draft.computeIfAbsent(date, PeriodSettingsController::defaults);
        for (int i = 0; i < times.size(); i++) {
            int index = i;
            Label slot = new Label(Integer.toString(i + 1));
            slot.setMinWidth(38);
            TextField input = new TextField(times.get(i));
            input.setId("time" + i);
            input.setPrefWidth(110);
            input.setAccessibleText(text("slot.label", i + 1));
            input.textProperty().addListener((obs, old, value) -> {
                times.set(index, value);
                error.setText("");
            });
            boolean blocked = unavailable.getOrDefault(date, Set.of()).contains(times.get(i));
            input.setEditable(!blocked);
            Label duration = new Label(text(blocked ? "blocked" : "duration"));
            duration.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(duration, Priority.ALWAYS);
            Button remove = new Button(text("remove"));
            remove.setDisable(blocked);
            remove.setAccessibleText(text("remove.label", i + 1));
            remove.setOnAction(event -> {
                times.remove(index);
                error.setText("");
                showDay(date);
            });
            HBox row = new HBox(12, slot, input, duration, remove);
            row.setAlignment(Pos.CENTER_LEFT);
            rows.getChildren().add(row);
        }
    }

    @FXML
    private void addSlot() {
        LocalDate date = dates.getSelectionModel().getSelectedItem();
        List<String> times = draft.get(date);
        times.add("");
        showDay(date);
        scroll.setVvalue(1);
        focusTime(times.size() - 1);
    }

    private void focusTime(int index) {
        TextField field = (TextField) rows.lookup("#time" + index);
        field.requestFocus();
        field.selectAll();
    }

    @FXML
    private void apply() {
        ExamPeriod candidate = new ExamPeriod(start.getValue(), dates.getItems().size());
        for (LocalDate date : dates.getItems()) {
            List<String> times = draft.computeIfAbsent(date, PeriodSettingsController::defaults);
            SortedSet<LocalTime> starts = new TreeSet<>();
            for (int i = 0; i < times.size(); i++) {
                try {
                    addStart(starts, times.get(i));
                } catch (IllegalArgumentException ex) {
                    dates.getSelectionModel().select(date);
                    dates.scrollTo(date);
                    error.setText(text("slot.error", DATE.format(date), i + 1, ex.getMessage()));
                    focusTime(i);
                    return;
                }
            }
            // An explicitly empty date must stay empty when the dialog is reopened.
            if (starts.isEmpty()) {
                candidate.getSlotsByDay().put(date, new ArrayList<>());
            }
            int index = 1;
            for (LocalTime time : starts) {
                TimeSlot slot = new TimeSlot(date, index++, time);
                candidate.addSlotToDay(date, slot);
                if (unavailable.getOrDefault(date, Set.of()).contains(TIME.format(time))) {
                    candidate.markUnavailable(slot);
                }
            }
        }
        if (candidate.getAllAvailableSlots().isEmpty()) {
            error.setText(text("empty.period"));
            return;
        }
        cancel();
        if (retry) main.applyAndRetry(candidate);
        else main.applyPeriod(candidate);
    }

    private static void addStart(Set<LocalTime> starts, String input) {
        LocalTime start;
        try {
            start = LocalTime.parse(input.strip(), TIME);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(text("bad.time"));
        }
        // Compare minutes from midnight so a slot ending at 00:00 cannot wrap around.
        int minute = start.toSecondOfDay() / 60;
        if (minute + TimeSlot.DURATION_MINUTES > MINUTES_PER_DAY) {
            throw new IllegalArgumentException(text("late.time"));
        }
        for (LocalTime other : starts) {
            if (start.equals(other)) {
                throw new IllegalArgumentException(text("duplicate"));
            }
            if (Math.abs(minute - other.toSecondOfDay() / 60) < TimeSlot.DURATION_MINUTES) {
                throw new IllegalArgumentException(text("overlap"));
            }
        }
        starts.add(start);
    }

    void retryAfterApply() {
        retry = true;
        applyButton.setText(text("retry.period"));
    }

    @FXML
    private void cancel() {
        start.getScene().getWindow().hide();
    }
}
