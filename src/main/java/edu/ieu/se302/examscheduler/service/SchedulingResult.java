package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Schedule;

import java.util.List;

/**
 * Encapsulates the outcome of a scheduling attempt.
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class SchedulingResult {

    /** High-level outcome of the scheduling attempt. */
    public enum Status {
        SUCCESS,
        NO_TIMETABLE
    }

    /** Detailed reason when the status is {@link Status#NO_TIMETABLE}. */
    public enum FailureKind {
        PROVEN_INFEASIBLE,
        SEARCH_COMPLETED_NO_RESULT,
        SEARCH_LIMIT_REACHED,
        CANCELLED
    }

    public Status status;
    public Schedule candidate;
    public FailureKind failureKind;
    public List<Course> unscheduledCourses;
    public List<String> reasons;
    public FeasibilityReport feasibility;
}
