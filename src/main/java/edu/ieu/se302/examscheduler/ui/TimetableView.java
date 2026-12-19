package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.service.ImportedData;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.value.ObservableValue;
import javafx.scene.control.*;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.function.Function;
import java.util.function.Supplier;

/** Common presentation wiring. Each view observes the same published timetable once. */
interface TimetableView {
    default void observe(ObservableValue<Schedule> source, Supplier<ImportedData> inputs) {
        source.addListener((obs, previous, current) -> refresh(current, inputs.get()));
    }

    /** Rebuilds this view from the shared schedule, or clears all selections when it is null. A preview supplies no imported data. */
    void refresh(Schedule current, ImportedData inputs);

    static <T> void prepare(TableView<T> table, String empty) {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label(empty));
        table.setFixedCellSize(35);
    }

    static <T> void dateColumn(TableView<T> table, int width, Function<T, LocalDate> date) {
        column(table, "Date", width, row -> MainController.DATE.format(date.apply(row)))
                .setComparator(Comparator.comparing(value -> LocalDate.parse(value, MainController.DATE)));
    }

    static <T, V> TableColumn<T, V> column(TableView<T> table, String title, int width, Function<T, V> value) {
        TableColumn<T, V> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setMinWidth(Math.min(width, 95));
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        column.setReorderable(false);
        column.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(V item, boolean empty) {
                super.updateItem(item, empty);
                String display = empty || item == null ? null : item.toString();
                setText(display);
                setTooltip(display != null && display.length() > 16 ? new Tooltip(display) : null);
            }
        });
        table.getColumns().add(column);
        return column;
    }

    static <T> void populate(ComboBox<T> box, Collection<T> choices) {
        T previous = box.getValue();
        box.getItems().setAll(choices);
        if (choices.isEmpty()) {
            box.setValue(null);
            if (box.isEditable()) box.getEditor().clear();
        } else if (previous != null && choices.contains(previous)) {
            box.setValue(previous);
        } else {
            box.getSelectionModel().selectFirst();
        }
        if (box.isEditable() && box.getValue() != null) box.getEditor().setText(box.getValue().toString());
    }
}
