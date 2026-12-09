package edu.ieu.se302.examscheduler.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Defines the exam period: its start date, number of days, and the
 * collection of time slots organised by day.
 *
 * <p>Design Document: Section 5.1 — Domain Model<br>
 * Owner: Fatih</p>
 */
public class ExamPeriod {

    private LocalDate startDate;
    private int numberOfDays;
    /** Time slots indexed by date, kept in chronological order. */
    private Map<LocalDate, List<TimeSlot>> slotsByDay;
    private List<TimeSlot> unavailableSlots;

    /**
     * Creates a new ExamPeriod.
     *
     * @param startDate    first day of the exam period
     * @param numberOfDays total length of the exam period in days
     */
    public ExamPeriod(LocalDate startDate, int numberOfDays) {
        this.startDate = startDate;
        this.numberOfDays = numberOfDays;
        this.slotsByDay = new TreeMap<>();
        this.unavailableSlots = new ArrayList<>();
    }

    /**
     * Copy constructor — produces an independent deep copy of {@code other}.
     * Used by {@code RelaxationPolicy} (ASM-10) to try relaxed variants
     * without modifying the original period.
     *
     * @param other the exam period to copy
     */
    public ExamPeriod(ExamPeriod other) {
        throw new UnsupportedOperationException("TODO");
    }

    // -------------------------------------------------------------------------
    // Getters
    // -------------------------------------------------------------------------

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

    // -------------------------------------------------------------------------
    // Mutations
    // -------------------------------------------------------------------------

    /**
     * Extends the exam period by one day (appends the next calendar day).
     */
    public void addDay() {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Adds a time slot to the specified day's slot list.
     *
     * @param d the target date
     * @param s the slot to add
     */
    public void addSlotToDay(LocalDate d, TimeSlot s) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Marks a slot as unavailable and records it in the unavailable list.
     *
     * @param s the slot to mark
     */
    public void markUnavailable(TimeSlot s) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Returns all slots across all days that are still marked as available.
     */
    public List<TimeSlot> getAllAvailableSlots() {
        throw new UnsupportedOperationException("TODO");
    }
}
