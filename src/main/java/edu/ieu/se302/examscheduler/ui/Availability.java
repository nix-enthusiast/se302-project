package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.Kind;
import edu.ieu.se302.examscheduler.model.ExamPeriod.Restriction;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/** Editing intent survives reopening and retry drafts. */
final class Availability {
    private final Map<LocalDate, List<Restriction>> rules = new HashMap<>();

    private void add(Restriction rule) {
        rules.computeIfAbsent(LocalDate.parse(rule.date()), ignored -> new ArrayList<>()).add(rule);
    }

    List<Restriction> restrictions() {
        return rules.values().stream().flatMap(List::stream).distinct().sorted(Restriction.ORDER).toList();
    }

    static Availability from(ExamPeriod period) {
        Availability result = new Availability();
        period.effectiveRestrictions().forEach(result::add);
        return result;
    }

    Availability copy() {
        Availability copy = new Availability();
        rules.forEach((date, list) -> copy.rules.put(date, new ArrayList<>(list)));
        return copy;
    }

    void retain(Set<LocalDate> dates) {
        rules.keySet().retainAll(dates);
    }

    boolean wholeDay(LocalDate date) {
        return rules.getOrDefault(date, List.of()).stream().anyMatch(r -> r.kind() == Kind.DAY);
    }

    boolean hasBlocks(LocalDate date) {
        return rules.getOrDefault(date, List.of()).stream().anyMatch(r -> r.kind() != Kind.EXCEPTION);
    }

    boolean allows(LocalDate date, LocalTime time) {
        return Restriction.allows(rules.getOrDefault(date, List.of()), time);
    }

    void blockDay(LocalDate date) {
        clear(date);
        add(new Restriction(Kind.DAY, date.toString(), 0, 1440));
    }

    void block(TimeRange range) {
        LocalDate date = range.from().toLocalDate();
        int start = range.from().toLocalTime().toSecondOfDay() / 60;
        int end = date.equals(range.until().toLocalDate()) ? range.until().toLocalTime().toSecondOfDay() / 60 : 1440;
        Restriction block = new Restriction(Kind.RANGE, date.toString(), start, end);
        add(block);
        rules.get(date).removeIf(r -> r.kind() == Kind.EXCEPTION && block.overlaps(r.start()));
    }

    void blockSlot(LocalDate date, LocalTime time) {
        int minute = time.toSecondOfDay() / 60;
        add(new Restriction(Kind.SLOT, date.toString(), minute, minute));
    }

    void unblock(LocalDate date, LocalTime time, List<String> starts) {
        // An explicit exception to a whole day converts its other rows to individual locks.
        if (wholeDay(date)) {
            clear(date);
            for (String start : starts) blockSlot(date, LocalTime.parse(start, TimeRange.TIME));
        }
        List<Restriction> day = rules.get(date);
        if (day == null) return;
        int minute = time.toSecondOfDay() / 60;
        day.removeIf(r -> r.kind() == Kind.SLOT && r.start() == minute);
        if (day.stream().anyMatch(r -> r.kind() == Kind.RANGE && r.overlaps(minute))) {
            add(new Restriction(Kind.EXCEPTION, date.toString(), minute, minute));
        }
        if (day.isEmpty()) clear(date);
    }

    void clear(LocalDate date) {
        rules.remove(date);
    }
}
