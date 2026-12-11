package edu.ieu.se302.examscheduler.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class ExamPeriod {

    private LocalDate startDate;
    private int numberOfDays;

    private Map<LocalDate, List<TimeSlot>> slotsByDay;
    private List<TimeSlot> unavailableSlots;

    public ExamPeriod(LocalDate startDate, int numberOfDays) {
        this.startDate = startDate;
        this.numberOfDays = numberOfDays;
        this.slotsByDay = new TreeMap<>();
        this.unavailableSlots = new ArrayList<>();
    }

    public ExamPeriod(ExamPeriod other) {
        if (other == null) throw new IllegalArgumentException("ExamPeriod cannot be null.");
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
            for (TimeSlot slot : daySlots) if (slot.isAvailable()) available.add(slot);
        }
        return available;
    }
    private static TimeSlot copySlot(TimeSlot original) {
        TimeSlot copy = new TimeSlot(original.getDate(), original.getSlotIndex(), original.getStartTime());
        copy.setAvailable(original.isAvailable());
        return copy;
    }

}
