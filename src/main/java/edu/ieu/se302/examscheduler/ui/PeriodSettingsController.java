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
import java.time.format.DateTimeParseException;
import java.util.*;

import static edu.ieu.se302.examscheduler.ui.MainController.DATE;
import static edu.ieu.se302.examscheduler.ui.MainController.text;
import static edu.ieu.se302.examscheduler.ui.TimeRange.TIME;

/** Edits an independent period draft, including blocked slots, before confirmation. */
public class PeriodSettingsController {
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
    @FXML private TextField blockFrom;
    @FXML private TextField blockUntil;
    @FXML private Button clearBlocks;
    @FXML private Button blockDay;
    @FXML private Button addButton;

    private MainController main;
    private boolean retry;
    // Keep raw text, including incomplete edits, across date changes. No shared mutable slots.
    private final Map<LocalDate, List<String>> draft = new HashMap<>();
    private Availability availability;

    void configure(MainController main, ExamPeriod current) {
        this.main = main;
        availability = main.availabilityDraft();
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
                        if (availability.allows(date, slot.getStartTime())) availability.blockSlot(date, slot.getStartTime());
                    }
                }
                draft.put(date, times);
            });
        }
        dates.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setText(empty ? null : DATE.format(date) + (availability.hasBlocks(date) ? "   •" : ""));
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

    private boolean blocked(LocalDate date, String input) {
        try {
            return !availability.allows(date, LocalTime.parse(input.strip(), TIME));
        } catch (DateTimeParseException incomplete) {
            return false;
        }
    }

    private void showDay(LocalDate date) {
        dayTitle.setText(DATE.format(date));
        addButton.setDisable(availability.wholeDay(date));
        blockDay.setDisable(availability.wholeDay(date));
        clearBlocks.setDisable(!availability.hasBlocks(date));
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
            boolean blocked = blocked(date, times.get(i));
            input.setEditable(!blocked);
            if (blocked) input.getStyleClass().add("blocked");
            Label duration = new Label(text(blocked ? "blocked" : "duration"));
            if (!blocked) input.textProperty().addListener((obs, old, value) ->
                    duration.setText(text(blocked(date, value) ? "blocked" : "duration")));
            duration.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(duration, Priority.ALWAYS);
            Button remove = new Button(blocked ? "Unblock" : text("remove"));
            remove.setAccessibleText(blocked ? "Unblock slot " + (i + 1) : text("remove.label", i + 1));
            remove.setOnAction(event -> {
                if (blocked) {
                    availability.unblock(date, LocalTime.parse(times.get(index).strip(), TIME), times);
                } else {
                    times.remove(index);
                }
                refreshBlocks(date);
            });
            HBox row = new HBox(12, slot, input, duration, remove);
            row.setAlignment(Pos.CENTER_LEFT);
            rows.getChildren().add(row);
        }
    }

    @FXML
    private void blockWholeDay() {
        markBlocked(true);
    }

    @FXML
    private void blockInterval() {
        markBlocked(false);
    }

    private void markBlocked(boolean all) {
        LocalDate date = dates.getSelectionModel().getSelectedItem();
        if (date == null) return;
        List<String> times = draft.get(date);
        Set<LocalTime> starts = new TreeSet<>();
        try {
            for (String value : times) addStart(starts, value);
            if (all) availability.blockDay(date);
            else availability.block(TimeRange.parse(date, blockFrom.getText(), blockUntil.getText()));
        } catch (IllegalArgumentException ex) {
            error.setText(ex.getMessage());
            return;
        }
        times.replaceAll(String::strip);
        refreshBlocks(date);
    }

    @FXML
    private void clearDayBlocks() {
        LocalDate date = dates.getSelectionModel().getSelectedItem();
        availability.clear(date);
        refreshBlocks(date);
    }

    private void refreshBlocks(LocalDate date) {
        error.setText("");
        dates.refresh();
        showDay(date);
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
                if (!availability.allows(date, time)) {
                    candidate.markUnavailable(slot);
                }
            }
        }
        if (candidate.getAllAvailableSlots().isEmpty()) {
            error.setText(dates.getItems().stream().noneMatch(availability::hasBlocks) ? text("empty.period") : "Leave at least one available slot in the exam period.");
            return;
        }
        cancel();
        availability.retain(candidate.getSlotsByDay().keySet());
        main.acceptPeriod(candidate, availability, retry);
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
