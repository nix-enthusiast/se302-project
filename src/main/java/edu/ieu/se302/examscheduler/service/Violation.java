package edu.ieu.se302.examscheduler.service;

/**
 * Describes a single constraint violation found in a schedule.
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Deniz</p>
 */
public class Violation {

    /** Short rule identifier, e.g. "FR14". */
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
     * @param subject offending domain object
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
}
