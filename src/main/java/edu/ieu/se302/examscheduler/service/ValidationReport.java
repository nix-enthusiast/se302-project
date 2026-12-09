package edu.ieu.se302.examscheduler.service;

import java.util.List;

/**
 * Aggregates all {@link Violation} objects found during a schedule validation.
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Deniz</p>
 */
public class ValidationReport {

    private final List<Violation> violations;

    public ValidationReport(List<Violation> violations) {
        this.violations = violations;
    }

    /**
     * Returns {@code true} when no violations were found.
     */
    public boolean isValid() {
        return violations.isEmpty();
    }

    public List<Violation> getViolations() {
        return violations;
    }
}
