package edu.ieu.se302.examscheduler.service;

import java.util.Objects;

/**
 * Describes a single constraint violation found in a schedule.
 *
 * <p>Violation objects are immutable. Two violations are equal when their
 * {@code rule}, {@code message} and {@code subject} are all equal.</p>
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Deniz</p>
 */
public class Violation {

    /** Short rule identifier, e.g. "FR8". */
    private final String rule;
    /** Human-readable English description of the violation. */
    private final String message;
    /** The domain object (Course, Student, TimeSlot, …) that caused the violation. */
    private final Object subject;

    /**
     * Creates a new Violation.
     *
     * @param rule    short rule tag
     * @param message English description
     * @param subject offending domain object (may be {@code null})
     */
    public Violation(String rule, String message, Object subject) {
        this.rule = rule;
        this.message = message;
        this.subject = subject;
    }

    public String getRule() {
        return rule;
    }

    public String getMessage() {
        return message;
    }

    public Object getSubject() {
        return subject;
    }

    // -------------------------------------------------------------------------
    // Object overrides
    // -------------------------------------------------------------------------

    /**
     * Returns {@code true} when rule, message and subject are all equal.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Violation other)) return false;
        return Objects.equals(rule, other.rule)
                && Objects.equals(message, other.message)
                && Objects.equals(subject, other.subject);
    }

    @Override
    public int hashCode() {
        return Objects.hash(rule, message, subject);
    }

    /**
     * Returns a compact string such as {@code [FR8] Student has two exams on the same day}.
     */
    @Override
    public String toString() {
        return "[" + rule + "] " + message;
    }
}
