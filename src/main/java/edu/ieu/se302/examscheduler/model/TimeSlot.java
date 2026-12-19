package edu.ieu.se302.examscheduler.model;

import java.time.LocalDate;
import java.time.LocalTime;

public class TimeSlot {

    // fixed slot duration in minutes (ASM-01)
    public static final int DURATION_MINUTES = 120;

    private LocalDate date;
    private int slotIndex;
    private LocalTime startTime;
    private int durationMinutes = DURATION_MINUTES;
    private boolean available = true;

    public TimeSlot(LocalDate date, int slotIndex, LocalTime startTime) {
        this.date = date;
        this.slotIndex = slotIndex;
        this.startTime = startTime;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public int getSlotIndex() {
        return slotIndex;
    }

    public void setSlotIndex(int slotIndex) {
        this.slotIndex = slotIndex;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public boolean isConsecutiveTo(TimeSlot other) {
        return other != null && date != null && date.equals(other.date)
                && startTime != null && other.startTime != null
                // Configured neighbors stay consecutive across breaks. A blocked
                // intermediate slot still separates two exams.
                && (slotIndex == other.slotIndex + 1 && startTime.isAfter(other.startTime)
                    || startTime.toSecondOfDay() == other.startTime.toSecondOfDay() + other.durationMinutes * 60);
    }

    public boolean overlapsWith(TimeSlot other) {
        if (other == null || date == null || startTime == null || other.date == null
                || other.startTime == null || !date.equals(other.date)) return false;
        // Keep midnight at the end of this day instead of wrapping back to zero.
        int start = startTime.toSecondOfDay();
        int otherStart = other.startTime.toSecondOfDay();
        return start < otherStart + other.durationMinutes * 60 && otherStart < start + durationMinutes * 60;
    }
}
