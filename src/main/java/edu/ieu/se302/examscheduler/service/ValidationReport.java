package edu.ieu.se302.examscheduler.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Aggregates all {@link Violation} objects found during a schedule validation.
 *
 * <p>Use the no-argument constructor to build a report incrementally with
 * {@link #add(Violation)}, or the list constructor to wrap an existing
 * collection. {@link #getViolations()} always returns an unmodifiable view.</p>
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Deniz</p>
 */
public class ValidationReport {

    private final List<Violation> violations;

    /**
     * Creates an empty ValidationReport.
     */
    public ValidationReport() {
        this.violations = new ArrayList<>();
    }

    /**
     * Creates a ValidationReport pre-populated from {@code violations}.
     * The list is copied defensively so the caller's list is not shared.
     *
     * @param violations initial list of violations
     */
    public ValidationReport(List<Violation> violations) {
        this.violations = new ArrayList<>(violations);
    }

    // -------------------------------------------------------------------------
    // Mutations
    // -------------------------------------------------------------------------

    /**
     * Appends a violation to this report.
     *
     * @param v the violation to record (must not be {@code null})
     */
    public void add(Violation v) {
        violations.add(v);
    }

    // -------------------------------------------------------------------------
    // Queries
    // -------------------------------------------------------------------------

    /**
     * Returns {@code true} when no violations were found.
     */
    public boolean isValid() {
        return violations.isEmpty();
    }

    /**
     * Returns an unmodifiable view of all recorded violations.
     */
    public List<Violation> getViolations() {
        return Collections.unmodifiableList(violations);
    }

    /**
     * Returns the total number of recorded violations.
     */
    public int size() {
        return violations.size();
    }

    /**
     * Returns all violations whose rule tag equals {@code rule}.
     *
     * @param rule the rule identifier to filter by (e.g. "FR8")
     * @return unmodifiable list of matching violations (may be empty)
     */
    public List<Violation> byRule(String rule) {
        return violations.stream()
                .filter(v -> v.getRule().equals(rule))
                .collect(Collectors.toUnmodifiableList());
    }

    /**
     * Returns a one-line human-readable summary.
     *
     * <p>Examples:
     * <ul>
     *   <li>{@code "Timetable is valid."} — when no violations</li>
     *   <li>{@code "3 violations found: FR8 (2), FR9 (1)"} — when violations exist</li>
     * </ul>
     * </p>
     */
    public String summary() {
        if (violations.isEmpty()) {
            return "Timetable is valid.";
        }
        // Count per rule, preserving insertion order of first occurrence
        Map<String, Long> counts = violations.stream()
                .collect(Collectors.groupingBy(Violation::getRule,
                        java.util.LinkedHashMap::new,
                        Collectors.counting()));

        String breakdown = counts.entrySet().stream()
                .map(e -> e.getKey() + " (" + e.getValue() + ")")
                .collect(Collectors.joining(", "));

        return violations.size() + " violation"
                + (violations.size() == 1 ? "" : "s")
                + " found: " + breakdown;
    }
}
