package edu.ieu.se302.examscheduler.ui;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;

/** Half-open range shared by the two time entry forms. Midnight may end the selected day. */
record TimeRange(LocalDateTime from, LocalDateTime until) {
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm")
            .withResolverStyle(ResolverStyle.STRICT);

    static TimeRange parse(LocalDate date, String start, String end) {
        if (date == null) throw new IllegalArgumentException("Select a date.");
        try {
            LocalDateTime from = date.atTime(LocalTime.parse(start.strip(), TIME));
            LocalDateTime until = end.strip().equals("24:00") ? date.plusDays(1).atStartOfDay()
                    : date.atTime(LocalTime.parse(end.strip(), TIME));
            if (!from.isBefore(until)) throw new IllegalArgumentException("Until must be later than From.");
            return new TimeRange(from, until);
        } catch (DateTimeException ex) {
            throw new IllegalArgumentException("Use 24-hour times in HH:mm format.");
        }
    }
}
