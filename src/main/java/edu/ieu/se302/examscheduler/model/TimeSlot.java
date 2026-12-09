package edu.ieu.se302.examscheduler.model;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Represents a fixed-length time slot within the exam period.
 * Each slot has a date, an index within that date, a start time, and
 * an availability flag.
 *
 * <p>ASM-01 fixes the slot duration at {@value DURATION_MINUTES} minutes.</p>
 *
 * <p>Design Document: Section 5.1 — Domain Model<br>
 * Owner: Fatih</p>
 */
public class TimeSlot {

    /** Fixed slot duration in minutes (ASM-01). */
    public static final int DURATION_MINUTES = 120;

    private LocalDate date;
    private int slotIndex;
    private LocalTime startTime;
    private int durationMinutes = DURATION_MINUTES;
    private boolean available = true;

    /**
     * Creates a new TimeSlot.
     *
     * @param date      the exam date
     * @param slotIndex position of this slot within the day (0-based)
     * @param startTime the wall-clock start time
     */
    public TimeSlot(LocalDate date, int slotIndex, LocalTime startTime) {
        this.date = date;
        this.slotIndex = slotIndex;
        this.startTime = startTime;
    }

    // -------------------------------------------------------------------------
    // Getters / setters
    // -------------------------------------------------------------------------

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

    // -------------------------------------------------------------------------
    // Temporal predicates
    // -------------------------------------------------------------------------

    /**
     * Returns {@code true} if this slot is on the same day as {@code other}
     * and immediately follows it (i.e., this slot's start time equals
     * {@code other}'s start time plus its duration).
     *
     * @param other the preceding time slot
     */
    public boolean isConsecutiveTo(TimeSlot other) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Returns {@code true} if this slot's time interval overlaps with
     * {@code other}'s time interval on the same day.
     *
     * @param other the time slot to check against
     */
    public boolean overlapsWith(TimeSlot other) {
        throw new UnsupportedOperationException("TODO");
    }
}
