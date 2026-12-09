package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Mutable working state used by the backtracking scheduler to track which
 * courses have been placed, the rooms allocated per slot, and the per-student
 * exam count per day (for the consecutive-day constraint).
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
class PartialTimetable {

    Map<Course, TimeSlot> slotOf;
    Map<TimeSlot, List<Course>> coursesIn;
    Map<Student, Map<LocalDate, Integer>> examsPerDay;
    Map<TimeSlot, SlotAllocation> rooms;

    /**
     * Places {@code course} in {@code slot} with the given room allocation
     * and updates all bookkeeping maps.
     */
    void place(Course course, TimeSlot slot, SlotAllocation allocation) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Removes the placement of {@code course} and reverses all bookkeeping
     * changes made by the corresponding {@link #place} call.
     */
    void remove(Course course) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Returns an independent deep copy of this partial timetable, suitable
     * for passing to a concurrent branch of the search.
     */
    PartialTimetable copy() {
        throw new UnsupportedOperationException("TODO");
    }
}
