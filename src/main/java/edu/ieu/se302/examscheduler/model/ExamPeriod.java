package edu.ieu.se302.examscheduler.model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class ExamPeriod {

    private LocalDate startDate;
    private int numberOfDays;

    private Map<LocalDate, List<TimeSlot>> slotsByDay;
    private List<TimeSlot> unavailableSlots;

    /** Slot flags alone cannot describe how to treat a new start inside a blocked interval. */
    public enum Kind { DAY, SLOT, RANGE, EXCEPTION }

    public record Restriction(Kind kind, String date, int start, int end) {
        public Restriction {
            LocalDate.parse(date);
            if (kind == null || start < 0 || start >= 1440 || end > 1440
                    || (kind == Kind.DAY && (start != 0 || end != 1440))
                    || (kind == Kind.RANGE && end <= start)
                    || ((kind == Kind.SLOT || kind == Kind.EXCEPTION) && end != start)) {
                throw new IllegalArgumentException("Invalid availability restriction.");
            }
        }

        public boolean overlaps(int minute) {
            return minute < end && minute + TimeSlot.DURATION_MINUTES > start;
        }

        /** Exceptions lift range blocks only. A whole day or explicit slot always wins. */
        public static boolean allows(List<Restriction> rules, LocalTime time) {
            int minute = time.toSecondOfDay() / 60;
            boolean inRange = false;
            boolean exception = false;
            for (Restriction rule : rules) {
                switch (rule.kind) {
                    case DAY -> { return false; }
                    case SLOT -> { if (rule.start == minute) return false; }
                    case RANGE -> inRange |= rule.overlaps(minute);
                    case EXCEPTION -> exception |= rule.start == minute;
                }
            }
            return !inRange || exception;
        }

        public static final Comparator<Restriction> ORDER = Comparator.comparing(Restriction::date)
                .thenComparing(Restriction::kind).thenComparingInt(Restriction::start)
                .thenComparingInt(Restriction::end);
    }

    private List<Restriction> restrictions = List.of();
    private Map<LocalDate, List<Restriction>> rulesByDate = Map.of();

    public List<Restriction> getRestrictions() {
        return restrictions;
    }

    public void setRestrictions(List<Restriction> restrictions) {
        this.restrictions = List.copyOf(restrictions);
        Map<LocalDate, List<Restriction>> grouped = new HashMap<>();
        for (Restriction rule : this.restrictions) {
            grouped.computeIfAbsent(LocalDate.parse(rule.date()), ignored -> new ArrayList<>()).add(rule);
        }
        rulesByDate = Map.copyOf(grouped);
    }

    /** Check a proposed start, including starts that are not in the current slot list. */
    public boolean allowsStart(LocalDate date, LocalTime time) {
        if (date == null || time == null) return false;
        List<Restriction> day = rulesByDate.get(date);
        return day == null || Restriction.allows(day, time);
    }

    /** Older files store disabled starts as flags only. Preserve richer rules where present. */
    public List<Restriction> effectiveRestrictions() {
        for (LocalDate date : rulesByDate.keySet()) {
            long offset = date.toEpochDay() - startDate.toEpochDay();
            if (offset < 0 || offset >= numberOfDays) {
                throw new IllegalArgumentException("Unavailable date outside the period.");
            }
        }
        List<Restriction> result = new ArrayList<>(restrictions);
        slotsByDay.forEach((date, slots) -> {
            for (TimeSlot slot : slots) {
                boolean allowed = allowsStart(date, slot.getStartTime());
                if (slot.isAvailable() && !allowed) {
                    throw new IllegalArgumentException("An available slot conflicts with a saved restriction.");
                }
                if (!slot.isAvailable() && allowed) {
                    int minute = slot.getStartTime().toSecondOfDay() / 60;
                    result.add(new Restriction(Kind.SLOT, date.toString(), minute, minute));
                }
            }
        });
        return result.stream().distinct().sorted(Restriction.ORDER).toList();
    }

    public ExamPeriod(LocalDate startDate, int numberOfDays) {
        this.startDate = startDate;
        this.numberOfDays = numberOfDays;
        this.slotsByDay = new TreeMap<>();
        this.unavailableSlots = new ArrayList<>();
    }

    public ExamPeriod(ExamPeriod other) {
        if (other == null) throw new IllegalArgumentException("ExamPeriod cannot be null.");
        this.restrictions = other.restrictions;
        this.rulesByDate = other.rulesByDate;
        this.startDate = other.startDate;
        this.numberOfDays = other.numberOfDays;
        this.slotsByDay = new TreeMap<>();
        this.unavailableSlots = new ArrayList<>();
        Map<TimeSlot, TimeSlot> copies = new java.util.IdentityHashMap<>();
        for (Map.Entry<LocalDate, List<TimeSlot>> entry : other.slotsByDay.entrySet()) {
            List<TimeSlot> daySlots = new ArrayList<>();
            for (TimeSlot original : entry.getValue()) {
                TimeSlot copy = copySlot(original);
                copies.put(original, copy);
                daySlots.add(copy);
            }
            this.slotsByDay.put(entry.getKey(), daySlots);
        }
        for (TimeSlot unavailable : other.unavailableSlots) {
            TimeSlot copy = copies.computeIfAbsent(unavailable, ExamPeriod::copySlot);
            this.unavailableSlots.add(copy);
            copy.setAvailable(false);
        }
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public int getNumberOfDays() {
        return numberOfDays;
    }

    public void setNumberOfDays(int numberOfDays) {
        this.numberOfDays = numberOfDays;
    }

    public Map<LocalDate, List<TimeSlot>> getSlotsByDay() {
        return slotsByDay;
    }

    public List<TimeSlot> getUnavailableSlots() {
        return unavailableSlots;
    }

    public void addDay() {
        LocalDate nextDate = startDate.plusDays(numberOfDays);
        LocalDate previousDate = nextDate.minusDays(1);
        List<TimeSlot> previousSlots = slotsByDay.getOrDefault(previousDate, List.of());
        List<TimeSlot> nextSlots = new ArrayList<>();
        for (TimeSlot previous : previousSlots) {
            TimeSlot copied = new TimeSlot(nextDate, previous.getSlotIndex(), previous.getStartTime());
            nextSlots.add(copied);
        }
        slotsByDay.put(nextDate, nextSlots);
        numberOfDays++;
    }

    public void addSlotToDay(LocalDate d, TimeSlot s) {
        if (d == null || s == null) throw new IllegalArgumentException("Date and time slot are required.");
        slotsByDay.computeIfAbsent(d, ignored -> new ArrayList<>()).add(s);
    }

    public void markUnavailable(TimeSlot s) {
        if (s == null) throw new IllegalArgumentException("Time slot cannot be null.");
        s.setAvailable(false);
        if (!unavailableSlots.contains(s)) unavailableSlots.add(s);
    }

    public List<TimeSlot> getAllAvailableSlots() {
        List<TimeSlot> available = new ArrayList<>();
        for (List<TimeSlot> daySlots : slotsByDay.values()) {
            for (TimeSlot slot : daySlots) {
                if (slot.isAvailable() && allowsStart(slot.getDate(), slot.getStartTime())) available.add(slot);
            }
        }
        return available;
    }
    private static TimeSlot copySlot(TimeSlot original) {
        TimeSlot copy = new TimeSlot(original.getDate(), original.getSlotIndex(), original.getStartTime());
        copy.setAvailable(original.isAvailable());
        return copy;
    }

}
