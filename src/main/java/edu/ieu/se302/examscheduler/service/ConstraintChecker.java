package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.TimeSlot;

/**
 * Checks functional requirements against a (complete or partial) schedule.
 *
 * <p>Design Document: Sections 5.2, 9.5, 9.9 — Service Layer<br>
 * Owner: Deniz</p>
 */
public class ConstraintChecker {

    /**
     * Returns {@code true} if placing {@code course} in {@code slot} would
     * not violate any hard constraint given the current partial timetable
     * and conflict graph.
     */
    public boolean canPlace(Course course,
                            TimeSlot slot,
                            PartialTimetable state,
                            ConflictGraph graph) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Fully validates {@code schedule} against all hard and soft constraints
     * and returns a report listing every violation found.
     */
    public ValidationReport check(Schedule schedule,
                                   ImportedData data,
                                   SchedulingOptions options) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Convenience method: calls {@link #check}, stores the result via
     * {@link Schedule#setValid}, and returns {@code true} iff the schedule
     * is valid.
     */
    public boolean validate(Schedule schedule,
                             ImportedData data,
                             SchedulingOptions options) {
        throw new UnsupportedOperationException("TODO");
    }
}
