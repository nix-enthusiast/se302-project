package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.TimeSlot;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.Kind;
import edu.ieu.se302.examscheduler.model.ExamPeriod.Restriction;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/** Editing intent survives reopening and retry drafts. */
final class Availability {
    private final Set<LocalDate> wholeDays = new HashSet<>();
    private final Map<LocalDate, Set<LocalTime>> blocked = new HashMap<>();
    private final Map<LocalDate, List<TimeRange>> ranges = new HashMap<>();
    private final Map<LocalDate, Set<LocalTime>> exceptions = new HashMap<>();

    List<Restriction> restrictions() {
        List<Restriction> result = new ArrayList<>();
        wholeDays.forEach(d -> result.add(new Restriction(Kind.DAY, d.toString(), 0, 1440)));
        blocked.forEach((d, times) -> times.forEach(t -> result.add(at(Kind.SLOT, d, t))));
        exceptions.forEach((d, times) -> times.forEach(t -> result.add(at(Kind.EXCEPTION, d, t))));
        ranges.forEach((d, intervals) -> intervals.forEach(r -> result.add(new Restriction(Kind.RANGE,
                d.toString(), r.from().toLocalTime().toSecondOfDay() / 60,
                d.equals(r.until().toLocalDate()) ? r.until().toLocalTime().toSecondOfDay() / 60 : 1440))));
        result.sort(Comparator.comparing(Restriction::date).thenComparing(Restriction::kind)
                .thenComparingInt(Restriction::start).thenComparingInt(Restriction::end));
        return result;
    }

    private static Restriction at(Kind kind, LocalDate date, LocalTime time) {
        int minute = time.toSecondOfDay() / 60;
        return new Restriction(kind, date.toString(), minute, minute);
    }

    static Availability from(ExamPeriod period) {
        Availability result = new Availability();
        for (Restriction r : period.getRestrictions()) {
            LocalDate date = LocalDate.parse(r.date());
            if (!period.getSlotsByDay().containsKey(date)) {
                throw new IllegalArgumentException("Unavailable date outside the period.");
            }
            LocalTime start = LocalTime.MIDNIGHT.plusMinutes(r.start());
            switch (r.kind()) {
                case DAY -> result.wholeDays.add(date);
                case SLOT -> result.blockSlot(date, start);
                case EXCEPTION -> result.exceptions.computeIfAbsent(date, d -> new HashSet<>()).add(start);
                case RANGE -> result.ranges.computeIfAbsent(date, d -> new ArrayList<>())
                        .add(new TimeRange(date.atTime(start), date.atStartOfDay().plusMinutes(r.end())));
            }
        }
        for (var day : period.getSlotsByDay().values()) {
            for (TimeSlot slot : day) {
                if (slot.isAvailable() && !result.allows(slot.getDate(), slot.getStartTime())) {
                    throw new IllegalArgumentException("An available slot conflicts with a saved restriction.");
                }
            }
        }
        return result;
    }

    Availability copy() {
        Availability copy = new Availability();
        copy.wholeDays.addAll(wholeDays);
        blocked.forEach((date, times) -> copy.blocked.put(date, new HashSet<>(times)));
        ranges.forEach((date, list) -> copy.ranges.put(date, new ArrayList<>(list)));
        exceptions.forEach((date, times) -> copy.exceptions.put(date, new HashSet<>(times)));
        return copy;
    }

    void retain(Set<LocalDate> dates) {
        wholeDays.retainAll(dates);
        blocked.keySet().retainAll(dates);
        ranges.keySet().retainAll(dates);
        exceptions.keySet().retainAll(dates);
    }

    boolean wholeDay(LocalDate date) {
        return wholeDays.contains(date);
    }

    boolean hasBlocks(LocalDate date) {
        return wholeDay(date) || blocked.containsKey(date) || ranges.containsKey(date);
    }

    boolean allows(LocalDate date, LocalTime time) {
        if (wholeDay(date) || blocked.getOrDefault(date, Set.of()).contains(time)) return false;
        if (exceptions.getOrDefault(date, Set.of()).contains(time)) return true;
        return ranges.getOrDefault(date, List.of()).stream().noneMatch(range -> overlaps(range, time));
    }

    private boolean overlaps(TimeRange range, LocalTime time) {
        var start = range.from().toLocalDate().atTime(time);
        return start.isBefore(range.until()) && java.time.Duration.between(start, range.from()).toMinutes() < TimeSlot.DURATION_MINUTES;
    }

    void blockDay(LocalDate date) {
        clear(date);
        wholeDays.add(date);
    }

    void block(TimeRange range) {
        LocalDate date = range.from().toLocalDate();
        ranges.computeIfAbsent(date, ignored -> new ArrayList<>()).add(range);
        if (exceptions.containsKey(date)) exceptions.get(date).removeIf(t -> overlaps(range, t));
    }

    void blockSlot(LocalDate date, LocalTime time) {
        blocked.computeIfAbsent(date, ignored -> new HashSet<>()).add(time);
    }

    void unblock(LocalDate date, LocalTime time, List<String> starts) {
        // An explicit exception to a whole day converts its other rows to individual locks.
        if (wholeDays.remove(date)) {
            for (String start : starts) blockSlot(date, LocalTime.parse(start, TimeRange.TIME));
        }
        if (blocked.containsKey(date)) {
            blocked.get(date).remove(time);
            if (blocked.get(date).isEmpty()) blocked.remove(date);
        }
        if (ranges.containsKey(date)) exceptions.computeIfAbsent(date, ignored -> new HashSet<>()).add(time);
    }

    void clear(LocalDate date) {
        wholeDays.remove(date);
        blocked.remove(date);
        ranges.remove(date);
        exceptions.remove(date);
    }
}
