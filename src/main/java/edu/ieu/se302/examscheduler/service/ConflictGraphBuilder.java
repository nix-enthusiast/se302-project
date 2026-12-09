package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Course;

import java.util.List;

/**
 * Builds a {@link ConflictGraph} from a list of courses by analysing shared
 * student enrolments.
 *
 * <p>Design Document: Section 5.2, 9.3 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class ConflictGraphBuilder {

    /**
     * Constructs the conflict graph for the given course list.
     *
     * @param courses list of all courses to include in the graph
     * @return the populated conflict graph
     */
    public ConflictGraph build(List<Course> courses) {
        throw new UnsupportedOperationException("TODO");
    }
}
