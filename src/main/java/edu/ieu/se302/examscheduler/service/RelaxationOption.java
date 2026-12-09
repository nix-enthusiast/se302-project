package edu.ieu.se302.examscheduler.service;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * A concrete suggestion for relaxing the exam period when no feasible
 * schedule could be found.
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class RelaxationOption {

    /** Kind of relaxation being proposed. */
    public enum Type {
        /** Add a new exam day to the period. */
        ADD_DAY,
        /** Add a new time slot to an existing day. */
        ADD_SLOT
    }

    public Type type;
    public LocalDate date;
    public LocalTime startTime;
    public int count;
    public String description;
}
